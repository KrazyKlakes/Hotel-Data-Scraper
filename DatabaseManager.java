package Project1;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DatabaseManager {
    private static final String DB_URL = "jdbc:sqlite:hotel_prices.db";
    private Connection connection;

    public DatabaseManager() {
        try {
            connection = DriverManager.getConnection(DB_URL);
        } catch (SQLException e) {
            System.err.println("Error connecting to database: " + e.getMessage());
        }
    }

    public void initializeDatabase() {
        String createTableSQL = """
            CREATE TABLE IF NOT EXISTS hotel_prices (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                hotel_name TEXT NOT NULL,
                city TEXT NOT NULL,
                check_in_date TEXT NOT NULL,
                price REAL NOT NULL,
                source TEXT NOT NULL DEFAULT 'Unknown',
                scraped_date TEXT NOT NULL,
                UNIQUE(hotel_name, city, check_in_date, source)
            )
        """;
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(createTableSQL);
            // Migrate old tables that lack the source column
            try {
                stmt.execute("ALTER TABLE hotel_prices ADD COLUMN source TEXT NOT NULL DEFAULT 'Unknown'");
            } catch (SQLException ignored) { /* column already exists */ }
        } catch (SQLException e) {
            System.err.println("Error initializing database: " + e.getMessage());
        }
    }

    public boolean insertHotelData(HotelData data) {
        String insertSQL = """
            INSERT OR REPLACE INTO hotel_prices
            (hotel_name, city, check_in_date, price, source, scraped_date)
            VALUES (?, ?, ?, ?, ?, ?)
        """;
        try (PreparedStatement pstmt = connection.prepareStatement(insertSQL)) {
            pstmt.setString(1, data.getHotelName());
            pstmt.setString(2, data.getCity());
            pstmt.setString(3, data.getCheckInDate().toString());
            pstmt.setDouble(4, data.getPrice());
            pstmt.setString(5, data.getSource() != null ? data.getSource() : "Unknown");
            pstmt.setString(6, data.getScrapedDate().toString());
            pstmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.err.println("Error inserting data: " + e.getMessage());
            return false;
        }
    }

    public List<HotelData> getLowestPricesByHotelCityAndSource(String hotel, String city, String source, int limit) {
        List<HotelData> results = new ArrayList<>();
        String query = """
            SELECT * FROM hotel_prices
            WHERE hotel_name = ? AND city = ? AND source = ?
            ORDER BY price ASC
            LIMIT ?
        """;
        try (PreparedStatement pstmt = connection.prepareStatement(query)) {
            pstmt.setString(1, hotel);
            pstmt.setString(2, city);
            pstmt.setString(3, source);
            pstmt.setInt(4, limit);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) results.add(createHotelDataFromResultSet(rs));
        } catch (SQLException e) {
            System.err.println("Error querying database: " + e.getMessage());
        }
        return results;
    }

    public List<HotelData> getLowestPricesByHotelAndCity(String hotel, String city, int limit) {
        List<HotelData> results = new ArrayList<>();
        String query = """
            SELECT * FROM hotel_prices
            WHERE hotel_name = ? AND city = ?
            ORDER BY price ASC
            LIMIT ?
        """;
        try (PreparedStatement pstmt = connection.prepareStatement(query)) {
            pstmt.setString(1, hotel);
            pstmt.setString(2, city);
            pstmt.setInt(3, limit);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) results.add(createHotelDataFromResultSet(rs));
        } catch (SQLException e) {
            System.err.println("Error querying database: " + e.getMessage());
        }
        return results;
    }

    public List<HotelData> getAllHotelData() {
        List<HotelData> results = new ArrayList<>();
        String query = "SELECT * FROM hotel_prices ORDER BY hotel_name, city, source, price";
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(query)) {
            while (rs.next()) results.add(createHotelDataFromResultSet(rs));
        } catch (SQLException e) {
            System.err.println("Error querying database: " + e.getMessage());
        }
        return results;
    }

    private HotelData createHotelDataFromResultSet(ResultSet rs) throws SQLException {
        HotelData data = new HotelData();
        data.setId(rs.getInt("id"));
        data.setHotelName(rs.getString("hotel_name"));
        data.setCity(rs.getString("city"));
        data.setCheckInDate(LocalDate.parse(rs.getString("check_in_date")));
        data.setPrice(rs.getDouble("price"));
        data.setScrapedDate(LocalDate.parse(rs.getString("scraped_date")));
        try { data.setSource(rs.getString("source")); } catch (SQLException ignored) {}
        return data;
    }

    public void clearAllData() {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("DELETE FROM hotel_prices");
        } catch (SQLException e) {
            System.err.println("Error clearing data: " + e.getMessage());
        }
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException e) {
            System.err.println("Error closing database: " + e.getMessage());
        }
    }
}
