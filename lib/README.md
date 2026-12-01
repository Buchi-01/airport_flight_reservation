# External Dependencies (`lib/`)

This directory holds the MySQL JDBC driver required at compile/runtime by the server.
Compiled `.jar` binaries are excluded from Git tracking via `.gitignore`.

## Setup

1. Download **MySQL Connector/J** (platform-independent ZIP/TAR) from the official MySQL site or Maven Central:
   - Official downloads: https://dev.mysql.com/downloads/connector/j/
   - Maven Central (`com.mysql:mysql-connector-j`)
2. Extract and place `mysql-connector-j-<version>.jar` directly into this `lib/` folder.
3. Compile and run the server with `-cp "out;lib/*"` (Windows) or `-cp "out:lib/*"` (macOS/Linux).
