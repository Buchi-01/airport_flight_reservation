package server;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Provides JDBC connections to the MySQL database.
 * Configuration priority: environment variables (DB_URL, DB_USER, DB_PASS)
 * -> local db.properties file -> default local MySQL values.
 */
public class DatabaseConnection {
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/airport_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASS = "";

    private static final String URL;
    private static final String USER;
    private static final String PASS;

    static {
        Properties props = new Properties();
        try (InputStream in = new FileInputStream("db.properties")) {
            props.load(in);
        } catch (IOException ignored) {
            // Optional local config file; fall back to env vars or defaults
        }

        URL = resolve("DB_URL", props.getProperty("db.url"), DEFAULT_URL);
        USER = resolve("DB_USER", props.getProperty("db.user"), DEFAULT_USER);
        PASS = resolve("DB_PASS", props.getProperty("db.password"), DEFAULT_PASS);
    }

    private static String resolve(String envKey, String propVal, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) return envVal.trim();
        if (propVal != null && !propVal.isBlank()) return propVal.trim();
        return fallback;
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }
}
