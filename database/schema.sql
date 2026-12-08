CREATE DATABASE IF NOT EXISTS railway_reservation;
USE railway_reservation;

CREATE TABLE IF NOT EXISTS trains (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    train_number VARCHAR(20) NOT NULL UNIQUE,
    train_name VARCHAR(100) NOT NULL,
    source_station VARCHAR(100) NOT NULL,
    destination_station VARCHAR(100) NOT NULL,
    departure_time TIME NOT NULL,
    arrival_time TIME NOT NULL,
    duration_minutes INT NOT NULL,
    fare DECIMAL(10, 2) NOT NULL,
    available_seats INT NOT NULL DEFAULT 0,
    class_type VARCHAR(40) NOT NULL DEFAULT 'All Classes'
);

CREATE TABLE IF NOT EXISTS bookings (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    booking_reference VARCHAR(20) NOT NULL UNIQUE,
    train_number VARCHAR(20) NOT NULL,
    train_name VARCHAR(100) NOT NULL,
    username VARCHAR(120) NOT NULL,
    passenger_name VARCHAR(120) NOT NULL,
    journey_date DATE NOT NULL,
    passenger_count INT NOT NULL,
    travel_class VARCHAR(40) NOT NULL DEFAULT 'All Classes',
    fare DECIMAL(10, 2) NOT NULL,
    seats VARCHAR(120),
    status ENUM('CONFIRMED', 'PENDING', 'CANCELLED') NOT NULL DEFAULT 'CONFIRMED',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_booking_train_number FOREIGN KEY (train_number) REFERENCES trains(train_number)
);

CREATE TABLE IF NOT EXISTS booking_payments (
    idempotency_key VARCHAR(64) PRIMARY KEY,
    username VARCHAR(120) NOT NULL,
    train_number VARCHAR(20) NOT NULL,
    passenger_name VARCHAR(120) NOT NULL,
    journey_date DATE NOT NULL,
    passenger_count INT NOT NULL,
    travel_class VARCHAR(40) NOT NULL,
    payment_method VARCHAR(20) NOT NULL,
    payment_status VARCHAR(20) NOT NULL,
    amount DECIMAL(10, 2) NOT NULL,
    booking_reference VARCHAR(20) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_booking_payments_reference (booking_reference)
);

INSERT IGNORE INTO trains (train_number, train_name, source_station, destination_station, departure_time, arrival_time, duration_minutes, fare, available_seats, class_type) VALUES
('12001', 'Rajdhani Express', 'New Delhi', 'Mumbai Central', '16:55:00', '08:35:00', 940, 1840.00, 48, 'All Classes'),
('12951', 'Mumbai Rajdhani', 'New Delhi', 'Mumbai Central', '17:15:00', '08:35:00', 920, 2150.00, 22, 'All Classes'),
('12430', 'Bengaluru Express', 'New Delhi', 'Bengaluru', '21:00:00', '05:30:00', 1470, 1680.00, 16, 'All Classes'),
('12259', 'Shatabdi Express', 'New Delhi', 'Jaipur', '06:45:00', '09:40:00', 175, 520.00, 40, 'All Classes'),
('12559', 'Gorakhpur Express', 'New Delhi', 'Lucknow', '08:20:00', '16:10:00', 470, 690.00, 32, 'All Classes'),
('12859', 'Kolkata Mail', 'New Delhi', 'Howrah', '20:45:00', '10:50:00', 845, 1420.00, 28, 'All Classes'),
('12715', 'Sampark Kranti', 'New Delhi', 'Patna', '07:30:00', '18:05:00', 635, 980.00, 26, 'All Classes'),
('22101', 'Pune Express', 'New Delhi', 'Pune', '23:10:00', '10:25:00', 1335, 1740.00, 24, 'All Classes'),
('12987', 'Hyderabad Express', 'New Delhi', 'Hyderabad', '21:30:00', '08:10:00', 1600, 1860.00, 18, 'All Classes'),
('14681', 'Chandigarh Mail', 'New Delhi', 'Chandigarh', '12:15:00', '15:50:00', 215, 410.00, 52, 'All Classes'),
('12919', 'Ahmedabad Superfast', 'New Delhi', 'Ahmedabad', '06:20:00', '14:40:00', 500, 860.00, 30, 'All Classes'),
('22691', 'Chennai Express', 'New Delhi', 'Chennai', '23:55:00', '11:40:00', 1425, 1960.00, 20, 'All Classes'),
('12089', 'Amritsar Shatabdi', 'New Delhi', 'Amritsar', '08:00:00', '12:40:00', 280, 580.00, 44, 'All Classes');
