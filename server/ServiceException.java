package server;

/** A user-facing error (bad input, seat taken, ...). The message is sent to the client. */
public class ServiceException extends Exception {
    public ServiceException(String message) { super(message); }
}
