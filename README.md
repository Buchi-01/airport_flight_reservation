# Airport Flight Information and Reservation System

A multi-client, centralized **Airport Flight Information and Reservation System** built with **Java TCP Socket Programming**, **Multithreading**, **Java Swing**, and **MySQL**.

Multiple passenger clients and admin clients connect concurrently to a central TCP server to search flights, inspect live seat maps, book or cancel tickets without double-booking, manage flight schedules, and receive real-time (plus offline queued) flight status notifications.

---

## Table of Contents

- [Problem Statement](#problem-statement)
- [System Architecture](#system-architecture)
- [Project Modules](#project-modules)
- [Technology Stack](#technology-stack)
- [Database Schema](#database-schema)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Wire Protocol Overview](#wire-protocol-overview)
- [Demo & Testing Scenarios](#demo--testing-scenarios)
- [Contributing](#contributing)
- [License](#license)

---

## Problem Statement

Airports and airline reservation platforms require reliable, concurrent access to shared flight and seat inventories. When multiple passengers query flights or attempt to reserve the exact same seat simultaneously, the system must serialize conflicting reservations accurately and keep every connected client synchronized without exposing the database directly to clients.

---

## System Architecture

The application follows a **multi-client, single-server TCP architecture** where only the central server communicates with the MySQL database:

```mermaid
flowchart TD
    C1["Passenger Client 1 (Swing)"]
    C2["Passenger Client 2 (Swing)"]
    C3["Passenger Client 3 (Swing)"]
    C4["Admin Client (Swing)"]

    S["Central Airport Server (ServerSocket :5000)"]
    DB[("MySQL Database (airport_db)")]

    C1 <-->|TCP Socket| S
    C2 <-->|TCP Socket| S
    C3 <-->|TCP Socket| S
    C4 <-->|TCP Socket| S
    S <-->|JDBC| DB
```

### Server Concurrency Model

- **`Server.java`** listens on TCP port `5000` (`Protocol.PORT`) and dispatches each accepted socket to a cached thread pool (`ExecutorService`).
- **`ClientHandler.java`** handles one connected client per thread, maintaining session state (`PASSENGER` or `ADMIN`).
- **`BookingService.java`** uses per-flight synchronization locks (`ConcurrentHashMap<String, Object>`) so concurrent bookings on *different* flights run in parallel while concurrent bookings on the *same* flight are strictly serialized to prevent duplicate seat reservations.
- **`Client.java`** runs a background daemon reader thread that routes asynchronous `NOTIFY` server pushes to the UI listener while placing synchronous command replies into a `BlockingQueue`.

For a deeper technical breakdown, see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## Project Modules

| Module | Description | Key Files |
|---|---|---|
| **1. User Registration & Login** | Passenger sign-up, email/username login, salted SHA-256 authentication, logout | `AuthenticationService.java`, `LoginFrame.java`, `RegisterFrame.java` |
| **2. Flight Information** | Browse flights, filter by source/destination, view schedules and statuses | `FlightService.java`, `FlightSearch.java` |
| **3. Seat Availability** | Interactive cabin seat map (rows `1..N`, seats `A–F`), total vs. booked seats | `FlightService.java`, `SeatSelection.java` |
| **4. Ticket Reservation** | Concurrent-safe seat booking, auto-generated booking IDs (`B1001+`), auto-subscription | `BookingService.java`, `SeatSelection.java` |
| **5. Ticket Cancellation** | View booking history, cancel confirmed reservations, immediately release seats | `BookingService.java`, `BookingHistory.java` |
| **6. Admin Management** | Add flights, update schedules/status/delays, remove cancelled flights, view all bookings | `AdminPanel.java`, `FlightService.java`, `NotificationService.java` |

---

## Technology Stack

| Component | Technology |
|---|---|
| Language | Java (JDK 17+) |
| Transport Protocol | TCP (`java.net.ServerSocket`, `java.net.Socket`) |
| I/O Streams | UTF-8 `BufferedReader` / `PrintWriter` over socket streams |
| Concurrency | `ExecutorService`, `ConcurrentHashMap`, per-flight synchronization |
| Desktop GUI | Java Swing (`client/*`) |
| Database | MySQL 8+ with JDBC (`mysql-connector-j`) |
| Password Security | Per-user 8-byte random salt + SHA-256 (`MessageDigest`) |

---

## Database Schema

Defined in [`database/airport.sql`](database/airport.sql):

- **`PASSENGER`**: `passenger_id`, `name`, `email` (unique), `password_hash`
- **`ADMIN`**: `admin_id`, `username` (unique), `password_hash`
- **`FLIGHT`**: `flight_id`, `source`, `destination`, `departure`, `arrival`, `status`, `delay_minutes`, `total_seats`
- **`BOOKING`**: `booking_id` (starts at `1001`), `passenger_id`, `flight_id`, `seat_no`, `status`, `booked_at`
- **`NOTIFICATION`**: `notif_id`, `passenger_id`, `flight_id`, `message`, `created_at`, `delivered`

---

## Project Structure

```text
.
├── .github/                  # Issue/PR templates & GitHub Actions CI workflow
├── client/                   # Swing GUI & TCP client networking
│   ├── AdminPanel.java
│   ├── BookingHistory.java
│   ├── Client.java
│   ├── Dashboard.java
│   ├── FlightSearch.java
│   ├── LoginFrame.java
│   ├── RegisterFrame.java
│   ├── SeatSelection.java
│   └── UiUtil.java
├── common/                   # Shared wire protocol constants & message codec
│   ├── Message.java
│   └── Protocol.java
├── database/
│   └── airport.sql           # Schema + sample flights + default admin account
├── docs/
│   └── ARCHITECTURE.md       # Detailed design, threading & protocol reference
├── lib/
│   └── README.md             # Instructions for MySQL Connector/J JAR
├── scripts/                  # Convenience build & launch scripts (Windows/Unix)
├── server/                   # Multi-threaded TCP server & business services
│   ├── AuthenticationService.java
│   ├── BookingService.java
│   ├── ClientHandler.java
│   ├── DatabaseConnection.java
│   ├── FlightService.java
│   ├── NotificationService.java
│   ├── Server.java
│   └── ServiceException.java
├── db.properties.example     # Template for local MySQL credentials
├── CONTRIBUTING.md
├── LICENSE
└── README.md
```

---

## Getting Started

### Prerequisites

- **Java Development Kit (JDK) 17 or newer** (`javac` and `java` on `PATH`)
- **MySQL Server 8.0+**
- **MySQL Connector/J** JAR placed inside [`lib/`](lib/README.md) (e.g. `lib/mysql-connector-j-9.x.x.jar`)

### 1. Initialize the Database

```bash
mysql -u root -p < database/airport.sql
```

This creates `airport_db` with 5 sample flights (`AI101`, `AI202`, `6E303`, `UK404`, `SG505`) and a default admin account:

- **Admin Username:** `admin`
- **Admin Password:** `admin123`

### 2. Configure Database Credentials

Create a local `db.properties` file from the template (ignored by Git):

```bash
# Windows (PowerShell / CMD)
copy db.properties.example db.properties

# macOS / Linux
cp db.properties.example db.properties
```

Edit `db.properties` with your MySQL username and password:

```properties
db.url=jdbc:mysql://localhost:3306/airport_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
db.user=root
db.password=your_mysql_password_here
```

> Alternatively, set environment variables `DB_URL`, `DB_USER`, and `DB_PASS` (environment variables override `db.properties`).

### 3. Compile

```bash
# Windows
javac -cp "lib/*" -d out common/*.java server/*.java client/*.java

# macOS / Linux
javac -cp "lib/*" -d out common/*.java server/*.java client/*.java
```

Or use the provided helper scripts:
- Windows: `scripts\build.bat`
- macOS / Linux: `./scripts/build.sh`

### 4. Run Server and Clients

Start the central server first:

```bash
# Windows
java -cp "out;lib/*" server.Server
# or: scripts\run-server.bat

# macOS / Linux
java -cp "out:lib/*" server.Server
# or: ./scripts/run-server.sh
```

On startup, the server automatically prints both `localhost` and your **LAN IPv4 address(es)** (for example `192.168.1.42:5000`). You can optionally override the port with `--port=6000` (or `SERVER_PORT` / `server.port` in `db.properties`).

Start one or more client windows (on the same PC or on different PCs over the same Wi-Fi/LAN):

```bash
# Interactive connection prompt (enter host + port)
java -cp out client.Client
# or: scripts\run-client.bat  /  ./scripts/run-client.sh

# Or pass the server IP (and optional port) directly
java -cp out client.Client 192.168.1.42 5000
```

#### Connecting from Other PCs on the Same Wi-Fi / LAN

Clients on other systems do **not** need MySQL or the JDBC driver — only JDK 17+ and the compiled `out/` classes (`common/` + `client/`).

1. **Server PC:** Run `server.Server` and note the printed `Other LAN PCs` IP address (e.g., `192.168.1.42:5000`).
2. **Allow Firewall Port (Windows Server PC):** Run `scripts\allow-firewall.bat` as Administrator (or allow inbound TCP port `5000` in Windows Defender Firewall; on macOS/Linux allow port `5000` in `ufw`/`firewalld` if enabled). Make sure the Wi-Fi network profile is set to **Private** (not Public).
3. **Client PCs (same Wi-Fi/LAN):** Run `java -cp out client.Client`, enter the server's LAN IP (e.g., `192.168.1.42`) and port `5000`, and click **Connect**.

---

## Wire Protocol Overview

Messages are newline-delimited frames of the form `TYPE|arg1|arg2|...` with URL-encoded arguments (`common/Message.java`) so spaces, pipes, and special characters transmit safely. Table rows use `\t` as the column separator.

| Direction | Command | Purpose |
|---|---|---|
| Client -> Server | `REGISTER\|name\|email\|password` | Register a new passenger |
| Client -> Server | `LOGIN\|id\|password` | Authenticate passenger (email) or admin (username) |
| Client -> Server | `LOGOUT` / `QUIT` | Clear session / close connection |
| Client -> Server | `SEARCH\|from\|to` | Search flights (`-` acts as wildcard) |
| Client -> Server | `STATUS\|flightId` | Fetch single flight status |
| Client -> Server | `SEATS\|flightId` | Fetch total seats and comma-separated booked seats |
| Client -> Server | `BOOK\|flightId\|seatNo` | Reserve a seat (passenger only) |
| Client -> Server | `MYBOOKINGS` | List passenger's reservations |
| Client -> Server | `CANCEL\|bookingId` | Cancel a confirmed booking |
| Client -> Server | `SUBSCRIBE\|flightId` | Subscribe to live updates for a flight |
| Client -> Server | `NOTIFICATIONS` | Fetch offline queued notifications |
| Client -> Server | `ADD_FLIGHT\|...` | Add flight (admin only) |
| Client -> Server | `UPDATE_FLIGHT\|...` | Update schedule/status & notify passengers (admin only) |
| Client -> Server | `REMOVE_FLIGHT\|flightId` | Remove a `CANCELLED` flight (admin only) |
| Client -> Server | `ALL_BOOKINGS` | View all passenger bookings (admin only) |
| Server -> Client | `OK\|...` / `ERR\|reason` | Command response |
| Server -> Client | `NOTIFY\|message` | Asynchronous push notification |

---

## Demo & Testing Scenarios

1. **Concurrent Seat Booking Prevention**
   - Launch two passenger clients and open the seat map for `AI101`.
   - Attempt to book the same seat from both clients simultaneously; the server grants the first request and rejects the second with `"Seat <X> is already booked"`.
2. **Real-Time & Offline Flight Notifications**
   - Passenger 1 books `AI101` (auto-subscribed).
   - Admin updates `AI101` status to `DELAYED`. Online subscribed passengers receive an immediate popup; offline booked passengers receive queued updates upon their next login.
3. **Seat Release on Cancellation**
   - Passenger cancels their booking from **My Bookings**; the seat immediately turns green (available) for all clients.
4. **Admin Lifecycle Rules**
   - Admin updates a flight status to `CANCELLED`, then removes it from the schedule.

---

## Contributing

Contributions are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

## License

This project is licensed under the MIT License — see [LICENSE](LICENSE) for details.
