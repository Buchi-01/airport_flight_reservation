package server;

import common.Message;
import common.Protocol;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;

/** One instance (and one thread) per connected client. */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private volatile PrintWriter out;
    private volatile AuthenticationService.Session session;

    private final AuthenticationService auth = new AuthenticationService();
    private final FlightService flights = new FlightService();
    private final BookingService bookings = new BookingService();
    private final NotificationService notifications = new NotificationService();

    public ClientHandler(Socket socket) { this.socket = socket; }

    public Integer getPassengerId() {
        AuthenticationService.Session s = session;
        return (s != null && "PASSENGER".equals(s.role)) ? s.id : null;
    }

    public synchronized void send(Message m) {
        PrintWriter w = out;
        if (w != null) w.println(m.encode());
    }

    @Override
    public void run() {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            String line;
            while ((line = in.readLine()) != null) {
                Message req = Message.decode(line);
                Message resp;
                try {
                    resp = process(req);
                } catch (ServiceException e) {
                    resp = new Message(Protocol.ERR, e.getMessage());
                } catch (SQLException e) {
                    e.printStackTrace();
                    resp = new Message(Protocol.ERR, "Database error: " + e.getMessage());
                } catch (RuntimeException e) {
                    e.printStackTrace();
                    resp = new Message(Protocol.ERR, "Bad request");
                }
                send(resp);
                if (Protocol.QUIT.equals(req.getType())) break;
            }
        } catch (IOException e) {
            System.out.println("Connection error: " + e.getMessage());
        } finally {
            Server.unsubscribeAll(this);
            try { socket.close(); } catch (IOException ignored) { }
            System.out.println("Client disconnected: " + socket.getRemoteSocketAddress());
        }
    }

    private Message process(Message req) throws SQLException, ServiceException {
        switch (req.getType()) {
            case Protocol.REGISTER:
                auth.register(req.arg(0), req.arg(1), req.arg(2));
                return new Message(Protocol.OK, "Registration successful. You can now log in.");

            case Protocol.LOGIN: {
                AuthenticationService.Session s = auth.login(req.arg(0), req.arg(1));
                if (s == null) throw new ServiceException("Invalid login credentials");
                session = s;
                if (s.role.equals("PASSENGER"))
                    for (String f : bookings.confirmedFlightIds(s.id)) Server.subscribe(f, this);
                return new Message(Protocol.OK, s.role, s.name);
            }

            case Protocol.LOGOUT:
                session = null;
                Server.unsubscribeAll(this);
                return new Message(Protocol.OK, "Logged out");

            case Protocol.QUIT:
                return new Message(Protocol.OK, "Goodbye");

            case Protocol.SEARCH: {
                requireLogin();
                return new Message(Protocol.OK, flights.search(dash(req.arg(0)), dash(req.arg(1))));
            }

            case Protocol.STATUS: {
                requireLogin();
                return new Message(Protocol.OK, flights.status(flightId(req)));
            }

            case Protocol.SEATS: {
                requireLogin();
                FlightService.SeatInfo si = flights.seatInfo(flightId(req));
                return new Message(Protocol.OK, String.valueOf(si.total), String.join(",", si.booked));
            }

            case Protocol.BOOK: {
                requirePassenger();
                String fid = flightId(req);
                int id = bookings.book(session.id, fid, req.arg(1));
                Server.subscribe(fid, this);      // booked passengers get notifications automatically
                return new Message(Protocol.OK, "B" + id);
            }

            case Protocol.MY_BOOKINGS:
                requirePassenger();
                return new Message(Protocol.OK, bookings.myBookings(session.id));

            case Protocol.CANCEL: {
                requirePassenger();
                int id = bookingId(req.arg(0));
                String[] info = bookings.cancel(session.id, id);
                return new Message(Protocol.OK, "Booking B" + id + " cancelled. Seat " + info[1]
                        + " on flight " + info[0] + " is available again.");
            }

            case Protocol.SUBSCRIBE: {
                requirePassenger();
                String fid = flightId(req);
                flights.status(fid);              // throws if the flight does not exist
                Server.subscribe(fid, this);
                return new Message(Protocol.OK, "You will receive notifications for flight " + fid);
            }

            case Protocol.NOTIFICATIONS: {
                requirePassenger();
                return new Message(Protocol.OK, notifications.fetchPending(session.id));
            }

            case Protocol.ADD_FLIGHT: {
                requireAdmin();
                flights.add(flightId(req), req.arg(1).trim(), req.arg(2).trim(), req.arg(3), req.arg(4),
                        parseInt(req.arg(5)));
                return new Message(Protocol.OK, "Flight added");
            }

            case Protocol.UPDATE_FLIGHT: {
                requireAdmin();
                String fid = flightId(req);
                String dep = req.arg(1).trim(), arr = req.arg(2).trim(), st = req.arg(3).trim().toUpperCase();
                int reqDelay = req.arg(4).isBlank() ? 0 : parseInt(req.arg(4));
                int delayMinutes = flights.updateFlight(fid, dep, arr, st, reqDelay);
                String msg;
                if ("DELAYED".equals(st) && delayMinutes > 0) {
                    msg = "Flight " + fid + " is DELAYED by " + FlightService.formatDelayLong(delayMinutes)
                            + " (new departure: " + dep + ", arrival: " + arr + ")";
                } else if ("DELAYED".equals(st)) {
                    msg = "Flight " + fid + " is DELAYED (departs " + dep + ", arrives " + arr + ")";
                } else {
                    msg = "Flight " + fid + " updated: status " + st + ", departs " + dep + ", arrives " + arr;
                }
                Set<Integer> liveDelivered = Server.notifyFlight(fid, msg);
                notifications.queueOffline(fid, msg, bookings.confirmedPassengerIds(fid), liveDelivered);
                return new Message(Protocol.OK, "Flight updated and subscribers notified");
            }

            case Protocol.REMOVE_FLIGHT: {
                requireAdmin();
                String fid = flightId(req);
                List<Integer> bookedPassengers = bookings.confirmedPassengerIds(fid);
                flights.remove(fid);
                String msg = "Flight " + fid + " has been removed from the schedule";
                Set<Integer> liveDelivered = Server.notifyFlight(fid, msg);
                notifications.queueOffline(fid, msg, bookedPassengers, liveDelivered);
                return new Message(Protocol.OK, "Flight removed");
            }

            case Protocol.ALL_BOOKINGS:
                requireAdmin();
                return new Message(Protocol.OK, bookings.allBookings());

            default:
                throw new ServiceException("Unknown command");
        }
    }

    // ---- helpers ----
    private void requireLogin() throws ServiceException {
        if (session == null) throw new ServiceException("Please log in first");
    }
    private void requirePassenger() throws ServiceException {
        requireLogin();
        if (!session.role.equals("PASSENGER")) throw new ServiceException("Passenger account required");
    }
    private void requireAdmin() throws ServiceException {
        requireLogin();
        if (!session.role.equals("ADMIN")) throw new ServiceException("Admin access required");
    }
    private static String dash(String s) { return s == null || s.isBlank() ? "-" : s.trim(); }
    private static String flightId(Message m) { return m.arg(0).trim().toUpperCase(); }
    private static int parseInt(String s) throws ServiceException {
        try { return Integer.parseInt(s.trim()); }
        catch (NumberFormatException e) { throw new ServiceException("Number expected: " + s); }
    }
    private static int bookingId(String s) throws ServiceException {
        s = s.trim();
        if (s.startsWith("B") || s.startsWith("b")) s = s.substring(1);
        return parseInt(s);
    }
}
