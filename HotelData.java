package Project1;

import java.time.LocalDate;

public class HotelData {
    private int id;
    private String hotelName;
    private String city;
    private LocalDate checkInDate;
    private double price;
    private String source;        // e.g. "Booking.com", "Expedia", "Hotels.com"
    private LocalDate scrapedDate;

    public HotelData() {
        this.scrapedDate = LocalDate.now();
    }

    public HotelData(String hotelName, String city, LocalDate checkInDate, double price, String source) {
        this.hotelName = hotelName;
        this.city = city;
        this.checkInDate = checkInDate;
        this.price = price;
        this.source = source;
        this.scrapedDate = LocalDate.now();
    }

    // Getters
    public int getId()                  { return id; }
    public String getHotelName()        { return hotelName; }
    public String getCity()             { return city; }
    public LocalDate getCheckInDate()   { return checkInDate; }
    public double getPrice()            { return price; }
    public String getSource()           { return source; }
    public LocalDate getScrapedDate()   { return scrapedDate; }

    // Setters
    public void setId(int id)                           { this.id = id; }
    public void setHotelName(String hotelName)          { this.hotelName = hotelName; }
    public void setCity(String city)                    { this.city = city; }
    public void setCheckInDate(LocalDate checkInDate)   { this.checkInDate = checkInDate; }
    public void setPrice(double price)                  { this.price = price; }
    public void setSource(String source)                { this.source = source; }
    public void setScrapedDate(LocalDate scrapedDate)   { this.scrapedDate = scrapedDate; }

    @Override
    public String toString() {
        return String.format("%s in %s on %s via %s: $%.2f",
                hotelName, city, checkInDate, source, price);
    }
}
