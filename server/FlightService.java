package server;

import common.Protocol;

import java.sql.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FlightService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final List<String> STATUSES =
            Arrays.asList("ON TIME", "DELAYED", "BOARDING", "DEPARTED", "CANCELLED");

    private static final String SELECT =
            "SELECT f.flight_id,f.source,f.destination,f.departure,f.arrival,f.status,f.total_seats,"
          + "(f.total_seats-(SELECT COUNT(*) FROM BOOKING b WHERE b.flight_id=f.flight_id AND b.status='CONFIRMED')),"
          + "f.delay_minutes "
          + "FROM FLIGHT f ";

    public static void ensureSchema() throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS "
                   + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FLIGHT' AND COLUMN_NAME = 'delay_minutes'");
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                try (Statement st = c.createStatement()) {
                    st.executeUpdate("ALTER TABLE FLIGHT ADD COLUMN delay_minutes INT NOT NULL DEFAULT 0");
                }
            }
        }
    }

    public static String formatStatus(String status, int delayMinutes) {
        if ("DELAYED".equalsIgnoreCase(status) && delayMinutes > 0) {
            int h = delayMinutes / 60, m = delayMinutes % 60;
            String dur = m == 0 ? ("+" + h + "h")
                    : (h == 0 ? ("+" + m + "m") : ("+" + h + "h " + m + "m"));
            return "DELAYED (" + dur + ")";
        }
        return status;
    }

    public static String formatDelayLong(int delayMinutes) {
        int h = delayMinutes / 60, m = delayMinutes % 60;
        StringBuilder sb = new StringBuilder();
        if (h > 0) sb.append(h).append(h == 1 ? " hour" : " hours");
        if (m > 0) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(m).append(m == 1 ? " minute" : " minutes");
        }
        return sb.toString();
    }

    public static class SeatInfo {
        public final int total;
        public final List<String> booked;
        SeatInfo(int total, List<String> booked) { this.total = total; this.booked = booked; }
    }

    private static String row(ResultSet rs) throws SQLException {
        return String.join(Protocol.FIELD_SEP,
                rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getTimestamp(4).toLocalDateTime().format(FMT),
                rs.getTimestamp(5).toLocalDateTime().format(FMT),
                formatStatus(rs.getString(6), rs.getInt(9)),
                String.valueOf(rs.getInt(7)), String.valueOf(rs.getInt(8)));
    }

    /** Use "-" as a wildcard for source or destination. */
    public List<String> search(String from, String to) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT
                     + "WHERE (?='-' OR LOWER(f.source)=LOWER(?)) AND (?='-' OR LOWER(f.destination)=LOWER(?)) "
                     + "ORDER BY f.departure")) {
            ps.setString(1, from); ps.setString(2, from);
            ps.setString(3, to);   ps.setString(4, to);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(row(rs));
            }
        }
        return rows;
    }

    public String status(String flightId) throws SQLException, ServiceException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + "WHERE f.flight_id=?")) {
            ps.setString(1, flightId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new ServiceException("No such flight: " + flightId);
                return row(rs);
            }
        }
    }

    public SeatInfo seatInfo(String flightId) throws SQLException, ServiceException {
        try (Connection c = DatabaseConnection.getConnection()) {
            int total;
            try (PreparedStatement ps = c.prepareStatement("SELECT total_seats FROM FLIGHT WHERE flight_id=?")) {
                ps.setString(1, flightId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new ServiceException("No such flight: " + flightId);
                    total = rs.getInt(1);
                }
            }
            List<String> booked = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT seat_no FROM BOOKING WHERE flight_id=? AND status='CONFIRMED'")) {
                ps.setString(1, flightId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) booked.add(rs.getString(1));
                }
            }
            return new SeatInfo(total, booked);
        }
    }

    private static Timestamp parseTime(String s) throws ServiceException {
        try {
            return Timestamp.valueOf(LocalDateTime.parse(s.trim().replace(' ', 'T')));
        } catch (DateTimeParseException e) {
            throw new ServiceException("Use date format yyyy-MM-dd HH:mm (e.g. 2026-12-05 06:30)");
        }
    }

    public void add(String id, String src, String dst, String dep, String arr, int seats)
            throws SQLException, ServiceException {
        if (!id.matches("[A-Z0-9]{3,10}")) throw new ServiceException("Flight ID: 3-10 letters/digits");
        if (src.isBlank() || dst.isBlank()) throw new ServiceException("Source and destination are required");
        if (src.equalsIgnoreCase(dst)) throw new ServiceException("Source and destination must differ");
        if (seats <= 0 || seats > 300 || seats % 6 != 0)
            throw new ServiceException("Total seats must be a multiple of 6 (max 300)");
        Timestamp d = parseTime(dep), a = parseTime(arr);
        if (!a.after(d)) throw new ServiceException("Arrival must be after departure");

        try (Connection c = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM FLIGHT WHERE flight_id=?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) throw new ServiceException("Flight " + id + " already exists");
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO FLIGHT(flight_id,source,destination,departure,arrival,status,total_seats) "
                  + "VALUES(?,?,?,?,?,'ON TIME',?)")) {
                ps.setString(1, id); ps.setString(2, src.trim()); ps.setString(3, dst.trim());
                ps.setTimestamp(4, d); ps.setTimestamp(5, a); ps.setInt(6, seats);
                ps.executeUpdate();
            }
        }
    }

    public int updateFlight(String id, String dep, String arr, String status, int requestedDelayMinutes)
            throws SQLException, ServiceException {
        status = status.trim().toUpperCase();
        if (!STATUSES.contains(status)) throw new ServiceException("Invalid status. Use: " + STATUSES);
        Timestamp d = parseTime(dep), a = parseTime(arr);
        if (!a.after(d)) throw new ServiceException("Arrival must be after departure");
        try (Connection c = DatabaseConnection.getConnection()) {
            Timestamp oldDep;
            int oldDelay;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT departure, delay_minutes FROM FLIGHT WHERE flight_id=?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new ServiceException("No such flight: " + id);
                    oldDep = rs.getTimestamp(1);
                    oldDelay = rs.getInt(2);
                }
            }

            int delayMinutes = 0;
            if ("DELAYED".equals(status)) {
                if (requestedDelayMinutes > 0) {
                    delayMinutes = requestedDelayMinutes;
                } else {
                    long diff = Duration.between(oldDep.toLocalDateTime(), d.toLocalDateTime()).toMinutes();
                    delayMinutes = diff > 0 ? oldDelay + (int) diff : oldDelay;
                }
            }

            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE FLIGHT SET departure=?, arrival=?, status=?, delay_minutes=? WHERE flight_id=?")) {
                ps.setTimestamp(1, d);
                ps.setTimestamp(2, a);
                ps.setString(3, status);
                ps.setInt(4, delayMinutes);
                ps.setString(5, id);
                ps.executeUpdate();
            }
            return delayMinutes;
        }
    }

    /** Only cancelled flights can be removed. Their bookings are deleted by the DB (ON DELETE CASCADE). */
    public void remove(String id) throws SQLException, ServiceException {
        try (Connection c = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement("SELECT status FROM FLIGHT WHERE flight_id=?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new ServiceException("No such flight: " + id);
                    if (!"CANCELLED".equals(rs.getString(1)))
                        throw new ServiceException("Set the flight status to CANCELLED before removing it");
                }
            }
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM FLIGHT WHERE flight_id=?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
        }
    }
}
