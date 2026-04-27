package Project1;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Orchestrates hotel price fetching across multiple hotels, cities,
 * date ranges, and OTA sources using a parallel thread pool.
 *
 * Designed to be run from the GUI on a background thread.
 */
public class HotelAutomation {

    private static final int THREAD_POOL_SIZE = 8;

    private final DatabaseManager dbManager;
    private final XoteloApiService apiService;

    // Callbacks injected by the GUI
    private Consumer<String>     logCallback;       // called with each log line
    private BiConsumer<Integer, Integer> progressCallback; // (done, total)
    private Runnable             doneCallback;       // called when all done

    public HotelAutomation(DatabaseManager dbManager, XoteloApiService apiService) {
        this.dbManager  = dbManager;
        this.apiService = apiService;
    }

    public void setLogCallback(Consumer<String> cb)              { this.logCallback = cb; }
    public void setProgressCallback(BiConsumer<Integer,Integer> cb) { this.progressCallback = cb; }
    public void setDoneCallback(Runnable cb)                     { this.doneCallback = cb; }

    private void log(String msg) {
        System.out.println(msg);
        if (logCallback != null) logCallback.accept(msg);
    }

    /**
     * Main entry point — called by the GUI's "Run" button.
     * Runs entirely on a daemon background thread so the GUI stays responsive.
     */
    public void scrapeAndStore(
            List<String> hotels,
            List<String> cities,
            LocalDate startDate,
            LocalDate endDate,
            Set<String> selectedOtas) {

        Thread worker = new Thread(() -> {
            try {
                apiService.setSelectedOtas(selectedOtas);
                dbManager.initializeDatabase();

                List<LocalDate> dates = buildDateList(startDate, endDate);
                int total = hotels.size() * cities.size() * dates.size();
                log("▶ Starting — " + total + " date/hotel/city combinations");
                log("  Hotels : " + hotels);
                log("  Cities : " + cities);
                log("  Dates  : " + startDate + " → " + endDate + " (" + dates.size() + " nights)");
                log("  OTAs   : " + (selectedOtas.isEmpty() ? "All" : selectedOtas));
                log("  Threads: " + THREAD_POOL_SIZE);
                log("");

                ExecutorService pool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
                List<Future<?>> futures = new ArrayList<>();
                int[] done = {0};

                for (String hotel : hotels) {
                    for (String city : cities) {
                        for (LocalDate date : dates) {
                            final String h = hotel, c = city;
                            final LocalDate d = date;
                            futures.add(pool.submit(() -> {
                                try {
                                    Map<String, Double> prices = apiService.getPricesForHotel(h, c, d);
                                    if (prices.isEmpty()) {
                                        log("  ✗ No prices — " + h + " | " + c + " | " + d);
                                    } else {
                                        for (Map.Entry<String, Double> entry : prices.entrySet()) {
                                            HotelData data = new HotelData(h, c, d, entry.getValue(), entry.getKey());
                                            dbManager.insertHotelData(data);
                                        }
                                        log("  ✓ " + h + " | " + c + " | " + d + " — " + prices.size() + " OTA price(s) stored");
                                    }
                                } catch (Exception e) {
                                    log("  ⚠ Error — " + h + " | " + c + " | " + d + ": " + e.getMessage());
                                } finally {
                                    synchronized (done) {
                                        done[0]++;
                                        if (progressCallback != null) progressCallback.accept(done[0], total);
                                    }
                                }
                            }));
                        }
                    }
                }

                // Wait for all tasks
                pool.shutdown();
                pool.awaitTermination(2, TimeUnit.HOURS);

                log("");
                log("✅ Done! All data saved to hotel_prices.db");

            } catch (InterruptedException e) {
                log("⚠ Scraping interrupted.");
                Thread.currentThread().interrupt();
            } finally {
                if (doneCallback != null) doneCallback.run();
            }
        });

        worker.setDaemon(true);
        worker.start();
    }

    private List<LocalDate> buildDateList(LocalDate start, LocalDate end) {
        List<LocalDate> dates = new ArrayList<>();
        LocalDate cur = start;
        while (!cur.isAfter(end)) {
            dates.add(cur);
            cur = cur.plusDays(1);
        }
        return dates;
    }

    public List<HotelData> getLowestPrices(String hotel, String city, String source, int limit) {
        return dbManager.getLowestPricesByHotelCityAndSource(hotel, city, source, limit);
    }

    public List<HotelData> getAllData() {
        return dbManager.getAllHotelData();
    }

    public void close() {
        if (dbManager != null) dbManager.close();
    }
}
