package server;

import common.Protocol;

import java.sql.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class BookingService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    /** One lock object per flight: two clients can never reserve the same seat at the same time. */
    private static final ConcurrentHashMap<String, Object> LOCKS = new ConcurrentHashMap<>();

    public int book(int passengerId, String flightId, String seat) throws SQLException, ServiceException {
        seat = seat.trim().toUpperCase();
        if (!seat.matches("\\d{1,3}[A-F]")) throw new ServiceException("Invalid seat number");
        int row = Integer.parseInt(seat.substring(0, seat.length() - 1));

        Object lock = LOCKS.computeIfAbsent(flightId, k -> new Object());
        synchronized (lock) {
            try (Connection c = DatabaseConnection.getConnection()) {
                int total = 0;
                String status = null;
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT total_seats,status FROM FLIGHT WHERE flight_id=?")) {
                    ps.setString(1, flightId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new ServiceException("No such flight");
                        total = rs.getInt(1);
                        status = rs.getString(2);
                    }
                }
                if ("CANCELLED".equals(status)) throw new ServiceException("This flight has been cancelled");
                if ("DEPARTED".equals(status)) throw new ServiceException("This flight has already departed");
                if (row < 1 || row > total / 6) throw new ServiceException("Seat does not exist on this flight");

                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT COUNT(*) FROM BOOKING WHERE flight_id=? AND seat_no=? AND status='CONFIRMED'")) {
                    ps.setString(1, flightId);
                    ps.setString(2, seat);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        if (rs.getInt(1) > 0) throw new ServiceException("Seat " + seat + " is already booked");
                    }
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO BOOKING(passenger_id,flight_id,seat_no,status) VALUES(?,?,?,'CONFIRMED')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, passengerId);
                    ps.setString(2, flightId);
                    ps.setString(3, seat);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        return keys.getInt(1);
                    }
                }
            }
        }
    }

    /** Returns {flightId, seatNo} of the cancelled booking. */
    public String[] cancel(int passengerId, int bookingId) throws SQLException, ServiceException {
        try (Connection c = DatabaseConnection.getConnection()) {
            String flightId, seat, status;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT flight_id,seat_no,status FROM BOOKING WHERE booking_id=? AND passenger_id=?")) {
                ps.setInt(1, bookingId);
                ps.setInt(2, passengerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new ServiceException("Booking not found");
                    flightId = rs.getString(1);
                    seat = rs.getString(2);
                    status = rs.getString(3);
                }
            }
            if (!"CONFIRMED".equals(status)) throw new ServiceException("Booking is already cancelled");
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE BOOKING SET status='CANCELLED' WHERE booking_id=?")) {
                ps.setInt(1, bookingId);
                ps.executeUpdate();
            }
            return new String[]{flightId, seat};
        }
    }

    public List<String> myBookings(int passengerId) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT b.booking_id,b.flight_id,f.source,f.destination,f.departure,f.status,f.delay_minutes,b.seat_no,b.status "
                   + "FROM BOOKING b JOIN FLIGHT f ON b.flight_id=f.flight_id "
                   + "WHERE b.passenger_id=? ORDER BY b.booking_id DESC")) {
            ps.setInt(1, passengerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(String.join(Protocol.FIELD_SEP, "B" + rs.getInt(1), rs.getString(2),
                            rs.getString(3), rs.getString(4),
                            rs.getTimestamp(5).toLocalDateTime().format(FMT),
                            FlightService.formatStatus(rs.getString(6), rs.getInt(7)),
                            rs.getString(8), rs.getString(9)));
                }
            }
        }
        return rows;
    }

    public List<String> allBookings() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT b.booking_id,p.name,p.email,b.flight_id,b.seat_no,b.status "
                   + "FROM BOOKING b JOIN PASSENGER p ON b.passenger_id=p.passenger_id "
                   + "ORDER BY b.booking_id DESC")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(String.join(Protocol.FIELD_SEP, "B" + rs.getInt(1), rs.getString(2),
                            rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6)));
                }
            }
        }
        return rows;
    }

    public List<String> confirmedFlightIds(int passengerId) throws SQLException {
        List<String> ids = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT DISTINCT flight_id FROM BOOKING WHERE passenger_id=? AND status='CONFIRMED'")) {
            ps.setInt(1, passengerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getString(1));
            }
        }
        return ids;
    }

    public List<Integer> confirmedPassengerIds(String flightId) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT DISTINCT passenger_id FROM BOOKING WHERE flight_id=? AND status='CONFIRMED'")) {
            ps.setString(1, flightId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getInt(1));
            }
        }
        return ids;
    }
}
