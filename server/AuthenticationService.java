package server;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class AuthenticationService {

    public static class Session {
        public final String role;   // PASSENGER or ADMIN
        public final int id;
        public final String name;
        Session(String role, int id, String name) { this.role = role; this.id = id; this.name = name; }
    }

    public void register(String name, String email, String password) throws SQLException, ServiceException {
        if (name == null || name.isBlank()) throw new ServiceException("Name is required");
        if (email == null || !email.trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))
            throw new ServiceException("Enter a valid email address");
        if (password == null || password.length() < 6)
            throw new ServiceException("Password must be at least 6 characters");
        email = email.trim().toLowerCase();

        try (Connection c = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM PASSENGER WHERE email=?")) {
                ps.setString(1, email);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) throw new ServiceException("Email is already registered");
                }
            }
            String salt = newSalt();
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO PASSENGER(name,email,password_hash) VALUES(?,?,?)")) {
                ps.setString(1, name.trim());
                ps.setString(2, email);
                ps.setString(3, salt + ":" + hash(salt, password));
                ps.executeUpdate();
            }
        }
    }

    /** Passenger login uses email; admin login uses username. Returns null if invalid. */
    public Session login(String id, String password) throws SQLException {
        if (id == null || id.isBlank() || password == null) return null;
        try (Connection c = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT passenger_id,name,password_hash FROM PASSENGER WHERE email=?")) {
                ps.setString(1, id.trim().toLowerCase());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && verify(password, rs.getString(3)))
                        return new Session("PASSENGER", rs.getInt(1), rs.getString(2));
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT admin_id,username,password_hash FROM ADMIN WHERE username=?")) {
                ps.setString(1, id.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && verify(password, rs.getString(3)))
                        return new Session("ADMIN", rs.getInt(1), rs.getString(2));
                }
            }
        }
        return null;
    }

    private static String hash(String salt, String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((salt + password).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newSalt() {
        byte[] b = new byte[8];
        new SecureRandom().nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    private static boolean verify(String password, String stored) {
        String[] p = stored.split(":");
        if (p.length != 2) return false;
        return MessageDigest.isEqual(hash(p[0], password).getBytes(StandardCharsets.UTF_8),
                p[1].getBytes(StandardCharsets.UTF_8));
    }
}
