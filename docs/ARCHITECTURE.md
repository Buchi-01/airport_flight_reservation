# System Architecture & Technical Reference

This document details the internal design of the **Airport Flight Information and Reservation System**.

---

## 1. High-Level Architecture

The system enforces a strict **three-tier client-server boundary**:

1. **Presentation Layer (`client/`)**: Java Swing desktop UI (`LoginFrame`, `RegisterFrame`, `Dashboard`, `FlightSearch`, `SeatSelection`, `BookingHistory`, `AdminPanel`, `UiUtil`) and TCP network adapter (`Client`). Clients never import `java.sql.*` or hold database credentials.
2. **Application & Networking Layer (`server/` & `common/`)**: Multi-threaded TCP server (`Server`, `ClientHandler`) communicating via URL-encoded frames (`Message`, `Protocol`) and delegating business logic to domain services (`AuthenticationService`, `FlightService`, `BookingService`, `NotificationService`).
3. **Persistence Layer (`database/airport.sql`)**: MySQL relational schema (`PASSENGER`, `ADMIN`, `FLIGHT`, `BOOKING`, `NOTIFICATION`) accessed exclusively through `DatabaseConnection`.

---

## 2. Multi-Client Concurrency & Request Flow

```mermaid
sequenceDiagram
    participant P1 as Passenger Client 1
    participant P2 as Passenger Client 2
    participant S as Server (:5000)
    participant H1 as ClientHandler Thread 1
    participant H2 as ClientHandler Thread 2
    participant L as Per-Flight Lock (AI101)
    participant DB as MySQL

    P1->>S: TCP Connect
    S->>H1: pool.execute(ClientHandler)
    P2->>S: TCP Connect
    S->>H2: pool.execute(ClientHandler)

    par Simultaneous Seat Booking for AI101 12A
        P1->>H1: BOOK|AI101|12A
        P2->>H2: BOOK|AI101|12A
    end

    H1->>L: synchronized(lock("AI101"))
    L->>DB: Check seat 12A -> Free -> INSERT BOOKING
    DB-->>L: Booking ID 1001
    L-->>H1: Release lock
    H1-->>P1: OK|B1001

    H2->>L: synchronized(lock("AI101"))
    L->>DB: Check seat 12A -> Already CONFIRMED
    L-->>H2: Release lock (ServiceException)
    H2-->>P2: ERR|Seat 12A is already booked
```

### Why Per-Flight Locking?

Using a single global lock across all bookings would unnecessarily block a passenger booking `AI202` while another passenger is booking `AI101`. Instead, `BookingService` maintains:

```java
private static final ConcurrentHashMap<String, Object> LOCKS = new ConcurrentHashMap<>();
```

Each `flightId` gets its own monitor object via `LOCKS.computeIfAbsent(flightId, k -> new Object())`, ensuring:
- High throughput across different flights.
- Strict mutual exclusion for concurrent seat reservations on the same flight.

---

## 3. Asynchronous Notification Pipeline

`Client` splits incoming server traffic on a dedicated daemon reader thread:
- Frames beginning with `NOTIFY|` are routed immediately to `notificationListener` on the client UI (`Dashboard`), triggering a live status log entry and Swing alert dialog, and refreshing the flight/booking tables.
- All other frames (`OK|...`, `ERR|...`) are placed on a `LinkedBlockingQueue<Message>` consumed by the synchronized `Client.request(Message)` method (15-second timeout).

When an admin executes `UPDATE_FLIGHT` or `REMOVE_FLIGHT`:
1. `Server.notifyFlight(flightId, msg)` pushes live `NOTIFY` frames to currently connected, subscribed `ClientHandler` instances and returns the set of passenger IDs reached live.
2. `NotificationService.queueOffline(...)` persists rows in the `NOTIFICATION` table (`delivered = FALSE`) for any passenger with a `CONFIRMED` booking on that flight who was not reached live.
3. When a passenger logs in and opens `Dashboard`, the client calls `NOTIFICATIONS` to fetch and mark pending rows as `delivered = TRUE`.

---

## 4. Security Design

- **Password Storage**: `AuthenticationService` generates an 8-byte random salt (`SecureRandom`) per passenger and stores `hexSalt:hexSha256(salt + password)`. Verification uses constant-time `MessageDigest.isEqual`.
- **Role Enforcement**: `ClientHandler` guards every command with `requireLogin()`, `requirePassenger()`, or `requireAdmin()` based on the server-side `AuthenticationService.Session`.
- **SQL Safety**: All database queries use `PreparedStatement` parameter binding to prevent SQL injection.
- **Credential Isolation**: `DatabaseConnection` resolves credentials from `DB_URL` / `DB_USER` / `DB_PASS` environment variables or a local gitignored `db.properties` file.

---

## 5. Wire Protocol Format

Every frame is a single UTF-8 line terminated by `\n`:

```text
COMMAND|urlEncodedArg0|urlEncodedArg1|...
```

- **Encoding**: `URLEncoder.encode(arg, UTF_8)` / `URLDecoder.decode(arg, UTF_8)` prevents `|`, newlines, and Unicode characters from breaking frame parsing.
- **Table Rows**: Multi-column results (`SEARCH`, `STATUS`, `MYBOOKINGS`, `ALL_BOOKINGS`) encode each row as a separate argument with columns separated by `\t` (`Protocol.FIELD_SEP`).
