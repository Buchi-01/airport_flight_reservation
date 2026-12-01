# Contributing

Thank you for your interest in contributing to the **Airport Flight Information and Reservation System**!

## Development Setup

1. Fork the repository and clone your fork locally.
2. Install **JDK 17+** and **MySQL 8+**.
3. Place the MySQL Connector/J JAR in `lib/` (see [`lib/README.md`](lib/README.md)).
4. Import the schema:
   ```bash
   mysql -u root -p < database/airport.sql
   ```
5. Copy `db.properties.example` to `db.properties` and enter your local MySQL credentials.
6. Verify the build succeeds:
   ```bash
   javac -cp "lib/*" -d out common/*.java server/*.java client/*.java
   ```

## Submitting Changes

1. Create a feature or fix branch from `main`:
   ```bash
   git checkout -b feat/your-feature-name
   ```
2. Keep changes focused and clean:
   - Never commit `db.properties`, `.env`, compiled `out/` files, or `.jar` binaries.
   - Keep database access strictly inside `server/` — `client/` must only communicate over TCP via `common/Protocol` and `common/Message`.
   - Use `PreparedStatement` for all SQL queries.
   - Ensure the full project compiles with zero errors before opening a PR.
3. Write a clear commit message and open a Pull Request using the repository PR template.
