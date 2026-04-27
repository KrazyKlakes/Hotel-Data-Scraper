package Project1;

import com.google.gson.*;

import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calls the free Xotelo API (https://xotelo.com) — no API key required.
 *
 * Flow:
 *   1. searchHotelKey(hotelName, city)  →  TripAdvisor hotel_key  (cached in memory)
 *   2. getRates(hotel_key, checkIn, checkOut)  →  map of OTA → price
 *
 * One single call to getPricesForHotel() handles both steps automatically.
 */
public class XoteloApiService implements HotelService {

    private static final String BASE_URL      = "https://data.xotelo.com/api";
    private static final String RAPIDAPI_HOST = "xotelo-hotel-prices.p.rapidapi.com";

    // OTA codes returned by Xotelo → friendly display names
    private static final Map<String, String> OTA_NAMES = new LinkedHashMap<>();
    static {
        OTA_NAMES.put("BookingCom",   "Booking.com");
        OTA_NAMES.put("Expedia",      "Expedia");
        OTA_NAMES.put("HotelsCom2",   "Hotels.com");
        OTA_NAMES.put("Agoda",        "Agoda");
        OTA_NAMES.put("Tripadvisor",  "TripAdvisor");
        OTA_NAMES.put("Priceline",    "Priceline");
        OTA_NAMES.put("Travelocity",  "Travelocity");
    }

    // In-memory cache: "HotelName|City" → hotel_key
    private final Map<String, String> hotelKeyCache = new ConcurrentHashMap<>();

    // Which OTAs the user wants (set from GUI). Null/empty = return all.
    private Set<String> selectedOtas = new HashSet<>();

    public void setSelectedOtas(Set<String> otas) {
        this.selectedOtas = otas != null ? otas : new HashSet<>();
    }

    /** Returns the canonical OTA display names this service knows about. */
    public static List<String> getAllKnownOtaNames() {
        return new ArrayList<>(OTA_NAMES.values());
    }

    @Override
    public Map<String, Double> getPricesForHotel(String hotelName, String city, LocalDate checkInDate) {
        try {
            String key = hotelName + "|" + city;
            String hotelKey = hotelKeyCache.computeIfAbsent(key, k -> searchHotelKey(hotelName, city));

            if (hotelKey == null || hotelKey.isBlank()) {
                System.err.println("  [Xotelo] No hotel key found for: " + hotelName + " in " + city);
                return Collections.emptyMap();
            }

            return fetchRates(hotelKey, checkInDate, checkInDate.plusDays(1));

        } catch (Exception e) {
            System.err.println("  [Xotelo] Error: " + e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * Searches the Xotelo /search endpoint (via RapidAPI) to find the hotel_key.
     * Falls back to the direct Xotelo /list endpoint if RapidAPI fails.
     */
    private String searchHotelKey(String hotelName, String city) {
        // Try RapidAPI search endpoint first
        try {
            String query = URLEncoder.encode(hotelName + " " + city, StandardCharsets.UTF_8);
            String urlStr = "https://" + RAPIDAPI_HOST + "/search?query=" + query;

            HttpURLConnection conn = openConnection(urlStr, true);
            if (conn.getResponseCode() == 200) {
                JsonObject json = parseJson(conn);
                JsonArray results = json.getAsJsonArray("result");
                if (results != null && results.size() > 0) {
                    // Pick the best match
                    for (JsonElement el : results) {
                        JsonObject obj = el.getAsJsonObject();
                        String name = obj.has("name") ? obj.get("name").getAsString().toLowerCase() : "";
                        if (name.contains(hotelName.toLowerCase())) {
                            return obj.get("key").getAsString();
                        }
                    }
                    // If no name match, return first result
                    return results.get(0).getAsJsonObject().get("key").getAsString();
                }
            }
        } catch (Exception e) {
            System.err.println("  [Xotelo] RapidAPI search failed, trying /list: " + e.getMessage());
        }

        // Fallback: /list by location (less precise but works without RapidAPI)
        try {
            String locationQuery = URLEncoder.encode(city, StandardCharsets.UTF_8);
            String urlStr = BASE_URL + "/list?location_key=" + locationQuery + "&limit=20";
            HttpURLConnection conn = openConnection(urlStr, false);
            if (conn.getResponseCode() == 200) {
                JsonObject json = parseJson(conn);
                JsonObject result = json.getAsJsonObject("result");
                if (result != null) {
                    JsonArray list = result.getAsJsonArray("list");
                    if (list != null) {
                        for (JsonElement el : list) {
                            JsonObject obj = el.getAsJsonObject();
                            String name = obj.has("name") ? obj.get("name").getAsString().toLowerCase() : "";
                            if (name.contains(hotelName.toLowerCase())) {
                                return obj.get("key").getAsString();
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("  [Xotelo] /list fallback failed: " + e.getMessage());
        }

        return null;
    }

    /**
     * Calls /rates to get OTA prices for a specific hotel + date range.
     */
    private Map<String, Double> fetchRates(String hotelKey, LocalDate checkIn, LocalDate checkOut) {
        Map<String, Double> prices = new LinkedHashMap<>();
        try {
            String urlStr = String.format(
                "%s/rates?hotel_key=%s&chk_in=%s&chk_out=%s",
                BASE_URL,
                URLEncoder.encode(hotelKey, StandardCharsets.UTF_8),
                checkIn,
                checkOut
            );

            HttpURLConnection conn = openConnection(urlStr, false);
            if (conn.getResponseCode() != 200) return prices;

            JsonObject json = parseJson(conn);
            if (json.has("error") && !json.get("error").isJsonNull()) {
                System.err.println("  [Xotelo] API error: " + json.get("error").getAsString());
                return prices;
            }

            JsonObject result = json.getAsJsonObject("result");
            if (result == null) return prices;

            JsonArray rates = result.getAsJsonArray("rates");
            if (rates == null) return prices;

            for (JsonElement el : rates) {
                JsonObject rate = el.getAsJsonObject();
                String code = rate.has("code") ? rate.get("code").getAsString() : "";
                double price = rate.has("rate") ? rate.get("rate").getAsDouble() : 0;

                String displayName = OTA_NAMES.getOrDefault(code, code);

                // Filter to only selected OTAs if the user chose specific ones
                if (!selectedOtas.isEmpty() && !selectedOtas.contains(displayName)) continue;

                if (price > 0) {
                    prices.put(displayName, price);
                }
            }
        } catch (Exception e) {
            System.err.println("  [Xotelo] fetchRates error: " + e.getMessage());
        }
        return prices;
    }

    private HttpURLConnection openConnection(String urlStr, boolean useRapidApi) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10_000);
        conn.setReadTimeout(15_000);
        conn.setRequestProperty("Accept", "application/json");
        if (useRapidApi) {
            // RapidAPI key placeholder — user replaces this in config or GUI
            conn.setRequestProperty("X-RapidAPI-Key", RapidApiConfig.getKey());
            conn.setRequestProperty("X-RapidAPI-Host", RAPIDAPI_HOST);
        }
        return conn;
    }

    private JsonObject parseJson(HttpURLConnection conn) throws Exception {
        try (InputStreamReader reader = new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
