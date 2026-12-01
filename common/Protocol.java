package common;

/** Command names and constants shared by client and server. */
public final class Protocol {
    private Protocol() {}

    public static final int PORT = 5000;
    public static final String FIELD_SEP = "\t";      // separates columns inside one table row

    // Requests (client -> server)
    public static final String REGISTER = "REGISTER", LOGIN = "LOGIN", LOGOUT = "LOGOUT", QUIT = "QUIT",
            SEARCH = "SEARCH", STATUS = "STATUS", SEATS = "SEATS", BOOK = "BOOK",
            MY_BOOKINGS = "MYBOOKINGS", CANCEL = "CANCEL", SUBSCRIBE = "SUBSCRIBE",
            NOTIFICATIONS = "NOTIFICATIONS",
            ADD_FLIGHT = "ADD_FLIGHT", UPDATE_FLIGHT = "UPDATE_FLIGHT",
            REMOVE_FLIGHT = "REMOVE_FLIGHT", ALL_BOOKINGS = "ALL_BOOKINGS";

    // Responses (server -> client)
    public static final String OK = "OK", ERR = "ERR", NOTIFY = "NOTIFY";
}
