package server;

import common.Message;
import common.Protocol;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Server {
    /** flightId -> clients who want notifications for that flight */
    private static final Map<String, Set<ClientHandler>> subscribers = new ConcurrentHashMap<>();

    public static void subscribe(String flightId, ClientHandler h) {
        subscribers.computeIfAbsent(flightId, k -> ConcurrentHashMap.newKeySet()).add(h);
    }

    public static void unsubscribeAll(ClientHandler h) {
        for (Set<ClientHandler> s : subscribers.values()) s.remove(h);
    }

    public static Set<Integer> notifyFlight(String flightId, String text) {
        Set<Integer> delivered = new HashSet<>();
        Set<ClientHandler> set = subscribers.get(flightId);
        if (set == null) return delivered;
        Message m = new Message(Protocol.NOTIFY, text);
        for (ClientHandler h : set) {
            h.send(m);
            Integer pid = h.getPassengerId();
            if (pid != null) delivered.add(pid);
        }
        return delivered;
    }

    public static void main(String[] args) throws IOException {
        try (Connection c = DatabaseConnection.getConnection()) {
            FlightService.ensureSchema();
            NotificationService.ensureTable();
            System.out.println("Connected to MySQL database.");
        } catch (SQLException e) {
            System.out.println("Cannot connect to MySQL: " + e.getMessage());
            System.out.println("Check db.properties (or DB_URL/DB_USER/DB_PASS), run database/airport.sql and add the JDBC driver to the classpath.");
            return;
        }

        Properties props = loadLocalProperties();
        int port = resolvePort(args, props);
        String bindHost = resolveBindHost(args, props);

        ServerSocket serverSocket = (bindHost == null || "0.0.0.0".equals(bindHost))
                ? new ServerSocket(port)
                : new ServerSocket(port, 50, InetAddress.getByName(bindHost));

        ExecutorService pool = Executors.newCachedThreadPool();
        printConnectionInfo(port, bindHost);

        while (true) {
            Socket s = serverSocket.accept();
            System.out.println("Client connected: " + s.getRemoteSocketAddress());
            pool.execute(new ClientHandler(s));
        }
    }

    private static Properties loadLocalProperties() {
        Properties props = new Properties();
        try (InputStream in = new FileInputStream("db.properties")) {
            props.load(in);
        } catch (IOException ignored) { }
        return props;
    }

    private static int resolvePort(String[] args, Properties props) {
        for (String arg : args) {
            if (arg.startsWith("--port=")) return parsePort(arg.substring(7));
            if (arg.matches("\\d+")) return parsePort(arg);
        }
        String env = System.getenv("SERVER_PORT");
        if (env != null && !env.isBlank()) return parsePort(env);
        String prop = props.getProperty("server.port");
        if (prop != null && !prop.isBlank()) return parsePort(prop);
        return Protocol.PORT;
    }

    private static String resolveBindHost(String[] args, Properties props) {
        for (String arg : args) {
            if (arg.startsWith("--host=")) return arg.substring(7).trim();
        }
        String env = System.getenv("SERVER_HOST");
        if (env != null && !env.isBlank()) return env.trim();
        String prop = props.getProperty("server.host");
        if (prop != null && !prop.isBlank()) return prop.trim();
        return "0.0.0.0";
    }

    private static int parsePort(String raw) {
        try {
            int p = Integer.parseInt(raw.trim());
            if (p < 1 || p > 65535) throw new IllegalArgumentException();
            return p;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid port: " + raw + " (expected 1-65535)");
        }
    }

    private static void printConnectionInfo(int port, String bindHost) {
        System.out.println("Airport server listening on " + bindHost + ":" + port);
        System.out.println("  -> Same PC:       localhost:" + port);
        if (!"127.0.0.1".equals(bindHost) && !"localhost".equalsIgnoreCase(bindHost)) {
            List<String> lanAddresses = discoverLanIpv4Addresses();
            if (lanAddresses.isEmpty()) {
                System.out.println("  -> Other LAN PCs: <this machine's IPv4>:" + port);
            } else {
                for (String entry : lanAddresses) {
                    System.out.println("  -> Other LAN PCs: " + entry.replace("{PORT}", String.valueOf(port)));
                }
            }
            System.out.println("Tip: Ensure inbound TCP port " + port + " is allowed in your firewall.");
        }
    }

    private static List<String> discoverLanIpv4Addresses() {
        List<String> results = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface nif = ifaces.nextElement();
                if (!nif.isUp() || nif.isLoopback() || nif.isVirtual()) continue;
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                        results.add(addr.getHostAddress() + ":{PORT} (" + nif.getDisplayName() + ")");
                    }
                }
            }
        } catch (IOException ignored) { }
        return results;
    }
}
