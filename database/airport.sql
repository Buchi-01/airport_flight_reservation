-- Run:  mysql -u root -p < airport.sql
CREATE DATABASE IF NOT EXISTS airport_db;
USE airport_db;

DROP TABLE IF EXISTS NOTIFICATION;
DROP TABLE IF EXISTS BOOKING;
DROP TABLE IF EXISTS FLIGHT;
DROP TABLE IF EXISTS PASSENGER;
DROP TABLE IF EXISTS ADMIN;

CREATE TABLE PASSENGER (
    passenger_id  INT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(200) NOT NULL          -- salt:SHA-256(salt+password)
);

CREATE TABLE ADMIN (
    admin_id      INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(200) NOT NULL
);

CREATE TABLE FLIGHT (
    flight_id     VARCHAR(10) PRIMARY KEY,
    source        VARCHAR(50) NOT NULL,
    destination   VARCHAR(50) NOT NULL,
    departure     DATETIME NOT NULL,
    arrival       DATETIME NOT NULL,
    status        VARCHAR(20) NOT NULL DEFAULT 'ON TIME',
    delay_minutes INT NOT NULL DEFAULT 0,
    total_seats   INT NOT NULL                    -- multiple of 6 (rows of A-F)
);

CREATE TABLE BOOKING (
    booking_id   INT AUTO_INCREMENT PRIMARY KEY,
    passenger_id INT NOT NULL,
    flight_id    VARCHAR(10) NOT NULL,
    seat_no      VARCHAR(5) NOT NULL,
    status       VARCHAR(12) NOT NULL DEFAULT 'CONFIRMED',
    booked_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (passenger_id) REFERENCES PASSENGER(passenger_id),
    FOREIGN KEY (flight_id) REFERENCES FLIGHT(flight_id) ON DELETE CASCADE
) AUTO_INCREMENT = 1001;

CREATE TABLE NOTIFICATION (
    notif_id     INT AUTO_INCREMENT PRIMARY KEY,
    passenger_id INT NOT NULL,
    flight_id    VARCHAR(10) NOT NULL,
    message      VARCHAR(500) NOT NULL,
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    delivered    BOOLEAN NOT NULL DEFAULT FALSE,
    FOREIGN KEY (passenger_id) REFERENCES PASSENGER(passenger_id) ON DELETE CASCADE
);

-- Default admin:  username = admin   password = admin123
INSERT INTO ADMIN (username, password_hash) VALUES
('admin', 'a1b2c3d4e5f60718:9879a6c081970a685052bdaf0cba84347009c2f6f758c7a05257f5dcd6485ca8');

INSERT INTO FLIGHT(flight_id,source,destination,departure,arrival,status,total_seats) VALUES
('AI101','Bengaluru','Delhi',    '2026-12-05 06:30:00','2026-12-05 09:15:00','ON TIME',60),
('AI202','Bengaluru','Mumbai',   '2026-12-05 09:15:00','2026-12-05 11:00:00','ON TIME',48),
('6E303','Delhi','Bengaluru',    '2026-12-06 11:45:00','2026-12-06 14:30:00','ON TIME',60),
('UK404','Mumbai','Chennai',     '2026-12-06 14:00:00','2026-12-06 16:00:00','ON TIME',36),
('SG505','Chennai','Bengaluru',  '2026-12-07 18:20:00','2026-12-07 19:25:00','ON TIME',30);
