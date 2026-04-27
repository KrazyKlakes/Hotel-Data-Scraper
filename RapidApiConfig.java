package Project1;

/**
 * Holds the RapidAPI key used for the Xotelo hotel search endpoint.
 *
 * HOW TO GET A FREE KEY:
 *   1. Go to https://rapidapi.com/signup  (free account)
 *   2. Search for "Xotelo Hotel Prices"
 *   3. Subscribe to the FREE plan
 *   4. Copy your key from the "Header Parameters" section
 *   5. Paste it into the GUI when prompted, or set it here directly.
 *
 * NOTE: The /rates endpoint (actual price fetching) is completely free
 *       and does NOT require a key. The key is only needed for the
 *       hotel search/lookup step.
 */
public class RapidApiConfig {

    // Paste your key here directly if you don't want to enter it in the GUI every time.
    // Leave as "YOUR_RAPIDAPI_KEY_HERE" to be prompted in the GUI on first run.
    private static String rapidApiKey = "YOUR_RAPIDAPI_KEY_HERE";

    public static String getKey() {
        return rapidApiKey;
    }

    public static void setKey(String key) {
        rapidApiKey = key;
    }

    public static boolean isKeySet() {
        return rapidApiKey != null
            && !rapidApiKey.isBlank()
            && !rapidApiKey.equals("YOUR_RAPIDAPI_KEY_HERE");
    }
}
