package server;

import java.sql.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Stores flight notifications for booked passengers who are currently offline. */
public class NotificationService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public static void ensureTable() throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement()) {
            st.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS NOTIFICATION ("
                  + "notif_id INT AUTO_INCREMENT PRIMARY KEY, "
                  + "passenger_id INT NOT NULL, "
                  + "flight_id VARCHAR(10) NOT NULL, "
                  + "message VARCHAR(500) NOT NULL, "
                  + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                  + "delivered BOOLEAN NOT NULL DEFAULT FALSE, "
                  + "FOREIGN KEY (passenger_id) REFERENCES PASSENGER(passenger_id) ON DELETE CASCADE)");
        }
    }

    public void queueOffline(String flightId, String message,
                             List<Integer> bookedPassengerIds, Set<Integer> onlineDeliveredIds) throws SQLException {
        if (bookedPassengerIds.isEmpty()) return;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO NOTIFICATION(passenger_id, flight_id, message, delivered) VALUES(?,?,?,FALSE)")) {
            int count = 0;
            for (int pid : bookedPassengerIds) {
                if (onlineDeliveredIds.contains(pid)) continue;
                ps.setInt(1, pid);
                ps.setString(2, flightId);
                ps.setString(3, message);
                ps.addBatch();
                count++;
            }
            if (count > 0) ps.executeBatch();
        }
    }

    public List<String> fetchPending(int passengerId) throws SQLException {
        List<String> items = new ArrayList<>();
        int maxId = 0;
        try (Connection c = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT notif_id, message, created_at FROM NOTIFICATION "
                  + "WHERE passenger_id=? AND delivered=FALSE ORDER BY notif_id ASC")) {
                ps.setInt(1, passengerId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        maxId = rs.getInt(1);
                        String ts = rs.getTimestamp(3).toLocalDateTime().format(FMT);
                        items.add("[" + ts + "]  " + rs.getString(2));
                    }
                }
            }
            if (maxId > 0) {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE NOTIFICATION SET delivered=TRUE WHERE passenger_id=? AND delivered=FALSE AND notif_id<=?")) {
                    ps.setInt(1, passengerId);
                    ps.setInt(2, maxId);
                    ps.executeUpdate();
                }
            }
        }
        return items;
    }
}
