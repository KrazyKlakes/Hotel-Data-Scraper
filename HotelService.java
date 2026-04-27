package Project1;

import java.time.LocalDate;
import java.util.Map;

public interface HotelService {
    /**
     * Returns a map of OTA name -> price for the given hotel/city/date.
     * e.g. {"Booking.com" -> 189.0, "Expedia" -> 195.0}
     * Returns empty map if hotel not found or no prices available.
     */
    Map<String, Double> getPricesForHotel(String hotelName, String city, LocalDate checkInDate);
}
