package com.railway.reservation;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class ReservationService {
    private final JdbcTemplate jdbcTemplate;
    private final RailwayLinkedList<TrainState> trains = new RailwayLinkedList<>();
    private final RailwayLinkedList<Station> stations = new RailwayLinkedList<>();
    private final RailwayLinkedList<Passenger> passengers = new RailwayLinkedList<>();
    private final RailwayLinkedList<Reservation> bookings = new RailwayLinkedList<>();
    private final Deque<Reservation> cancellationStack = new ArrayDeque<>();
    private final AtomicInteger pnrSequence;
    private final RailwayGraph railwayGraph;
    private final RailwayTree railwayTree = new RailwayTree();

    public ReservationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.pnrSequence = new AtomicInteger(loadNextPnrSequence());
        ensureBookingPaymentsTable();
        this.railwayGraph = buildRailwayGraph();
        addTrain(new TrainState("12001", "Rajdhani Express", "New Delhi", "Mumbai Central", "16:55", "08:35", 940, 48, 1840));
        addTrain(new TrainState("12951", "Mumbai Rajdhani", "New Delhi", "Mumbai Central", "17:15", "08:35", 920, 22, 2150));
        addTrain(new TrainState("12430", "Bengaluru Express", "New Delhi", "Bengaluru", "21:00", "05:30", 1470, 16, 1680));
        addTrain(new TrainState("12259", "Shatabdi Express", "New Delhi", "Jaipur", "06:45", "09:40", 175, 40, 520));
        addTrain(new TrainState("12559", "Gorakhpur Express", "New Delhi", "Lucknow", "08:20", "16:10", 470, 32, 690));
        addTrain(new TrainState("12859", "Kolkata Mail", "New Delhi", "Howrah", "20:45", "10:50", 845, 28, 1420));
        addTrain(new TrainState("12715", "Sampark Kranti", "New Delhi", "Patna", "07:30", "18:05", 635, 26, 980));
        addTrain(new TrainState("22101", "Pune Express", "New Delhi", "Pune", "23:10", "10:25", 1335, 24, 1740));
        addTrain(new TrainState("12987", "Hyderabad Express", "New Delhi", "Hyderabad", "21:30", "08:10", 1600, 18, 1860));
        addTrain(new TrainState("14681", "Chandigarh Mail", "New Delhi", "Chandigarh", "12:15", "15:50", 215, 52, 410));
        addTrain(new TrainState("12919", "Ahmedabad Superfast", "New Delhi", "Ahmedabad", "06:20", "14:40", 500, 30, 860));
        addTrain(new TrainState("22691", "Chennai Express", "New Delhi", "Chennai", "23:55", "11:40", 1425, 20, 1960));
        addTrain(new TrainState("12089", "Amritsar Shatabdi", "New Delhi", "Amritsar", "08:00", "12:40", 280, 44, 580));
        addTrain(new TrainState("12193", "Yesvantpur - Jabalpur Express", "Bengaluru", "Jabalpur", "15:45", "23:10", 200, 34, 550));
        addTrain(new TrainState("12295", "Sanghamitra SF Express", "Bengaluru", "Jabalpur", "09:15 AM", "17:10", 280, 44, 580));
    }

    private void addTrain(TrainState train) {
        trains.add(train);
        railwayTree.insert(train);
        addStation(train.sourceStation);
        addStation(train.destinationStation);
    }

    public synchronized Reservation book(String trainNumber, String username, String passengerName, int passengerCount, LocalDate journeyDate, String travelClass) {
        TrainState train = findTrain(trainNumber);
        if (train == null) {
            throw new IllegalArgumentException("Train not found: " + trainNumber);
        }
        if (passengerCount < 1 || passengerCount > 6) {
            throw new IllegalArgumentException("Passengers must be between 1 and 6");
        }
        if (passengerName == null || passengerName.isBlank()) {
            throw new IllegalArgumentException("Passenger name is required");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("User login is required");
        }

        int[] allocatedSeats = allocateSeatsGreedily(train.seats, passengerCount);
        Reservation reservation = null;
        while (reservation == null) {
            String pnr = generatePnr();
            reservation = new Reservation(pnr, trainNumber, train.trainName, calculateFare(train.fare, travelClass), normalizeClass(travelClass), username.trim(), passengerName.trim(), passengerCount, journeyDate, allocatedSeats, "CONFIRMED");
            try {
                saveBooking(reservation);
                break;
            } catch (RuntimeException exception) {
                reservation = null;
                if (allocatedSeats.length > 0) {
                    for (int seat : allocatedSeats) {
                        train.seats[seat - 1] = false;
                    }
                }
                if (!isDuplicatePnrException(exception)) {
                    throw exception;
                }
            }
        }
        if (allocatedSeats.length == 0) {
            train.waitingList.offer(reservation);
            reservation.status = "WAITING";
        } else {
            train.reservations.add(reservation);
            bookings.add(reservation);
        }
        addPassenger(username.trim(), passengerName.trim());
        return reservation;
    }

    private String generatePnr() {
        return "RLY" + pnrSequence.getAndIncrement();
    }

    private int loadNextPnrSequence() {
        ensureBookingsTable();
        Integer maxNumber = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(SUBSTRING(booking_reference, 4) AS UNSIGNED)), 100000) FROM bookings",
                Integer.class
        );
        return maxNumber == null ? 100001 : maxNumber + 1;
    }

    private boolean isDuplicatePnrException(RuntimeException exception) {
        if (exception.getCause() == null) {
            return false;
        }
        String message = exception.getCause().toString();
        return message.contains("Duplicate entry") || message.contains("booking_reference");
    }

    public List<Reservation> findBookingsForUser(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("User login is required");
        }
        ensureBookingsTable();
        List<Reservation> results = jdbcTemplate.query("""
                SELECT booking_reference, train_number, train_name, fare, travel_class,
                       username, passenger_name, passenger_count, journey_date, seats, status
                FROM bookings WHERE username = ? ORDER BY created_at DESC
                """, (resultSet, rowNumber) -> new Reservation(
                resultSet.getString("booking_reference"),
                resultSet.getString("train_number"),
                resultSet.getString("train_name"),
                resultSet.getInt("fare"),
                resultSet.getString("travel_class"),
                resultSet.getString("username"),
                resultSet.getString("passenger_name"),
                resultSet.getInt("passenger_count"),
                resultSet.getDate("journey_date").toLocalDate(),
                parseSeats(resultSet.getString("seats")),
                resultSet.getString("status")), username);
        for (Reservation reservation : results) {
            if (bookings.find(existing -> existing.pnr.equals(reservation.pnr)) == null) {
                bookings.add(reservation);
            }
            addPassenger(reservation.username, reservation.passengerName);
        }
        return results;
    }

    private void saveBooking(Reservation reservation) {
        jdbcTemplate.update("""
                INSERT INTO bookings (booking_reference, train_number, train_name, username,
                    passenger_name, journey_date, passenger_count, travel_class, fare, seats, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, reservation.pnr, reservation.trainNumber, reservation.trainName, reservation.username,
                reservation.passengerName, reservation.journeyDate, reservation.passengerCount,
                reservation.travelClass, reservation.fare, formatSeats(reservation.seats), reservation.status);
    }

    @Transactional
    public synchronized Map<String, Object> processDemoPayment(PaymentBookingRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Booking details are required.");
        }

        String idempotencyKey = request.idempotencyKey() == null ? "" : request.idempotencyKey().trim();
        try {
            UUID.fromString(idempotencyKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("This booking session is invalid. Please start again.");
        }

        String trainNumber = request.trainNumber() == null ? "" : request.trainNumber().trim();
        String username = request.username() == null ? "" : request.username().trim();
        String passengerName = request.passengerName() == null ? "" : request.passengerName().trim();
        String travelClass = normalizeClass(request.travelClass());
        String paymentMethod = request.paymentMethod() == null
                ? "" : request.paymentMethod().trim().toUpperCase(Locale.ROOT);

        if (!List.of("UPI", "CARD", "CASH").contains(paymentMethod)) {
            throw new IllegalArgumentException("Choose a valid payment method.");
        }
        if (trainNumber.isBlank() || username.isBlank() || passengerName.isBlank() || request.journeyDate() == null) {
            throw new IllegalArgumentException("Train, account, passenger name, and journey date are required.");
        }
        if (request.passengers() < 1 || request.passengers() > 6) {
            throw new IllegalArgumentException("Passengers must be between 1 and 6.");
        }
        if (!List.of("All Classes", "AC First Class", "AC 2 Tier", "Sleeper").contains(travelClass)) {
            throw new IllegalArgumentException("Choose a valid travel class.");
        }
        if (!"CASH".equals(paymentMethod) && !request.paymentDetailsValidated()) {
            throw new IllegalArgumentException("Enter valid demo payment details before continuing.");
        }

        TrainState train = findTrain(trainNumber);
        if (train == null) {
            throw new IllegalArgumentException("Train not found: " + trainNumber);
        }
        int amount = calculateFare(train.fare, travelClass) * request.passengers();

        jdbcTemplate.update("""
                INSERT IGNORE INTO booking_payments
                    (idempotency_key, username, train_number, passenger_name, journey_date,
                     passenger_count, travel_class, payment_method, payment_status, amount)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)
                """, idempotencyKey, username, trainNumber, passengerName, request.journeyDate(),
                request.passengers(), travelClass, paymentMethod, amount);

        List<PaymentAttempt> attempts = jdbcTemplate.query("""
                SELECT username, train_number, passenger_name, journey_date, passenger_count,
                       travel_class, payment_method, payment_status, amount, booking_reference
                FROM booking_payments WHERE idempotency_key = ? FOR UPDATE
                """, (resultSet, rowNumber) -> new PaymentAttempt(
                resultSet.getString("username"),
                resultSet.getString("train_number"),
                resultSet.getString("passenger_name"),
                resultSet.getDate("journey_date").toLocalDate(),
                resultSet.getInt("passenger_count"),
                resultSet.getString("travel_class"),
                resultSet.getString("payment_method"),
                resultSet.getString("payment_status"),
                resultSet.getInt("amount"),
                resultSet.getString("booking_reference")), idempotencyKey);

        if (attempts.size() != 1) {
            throw new IllegalStateException("Unable to prepare this payment attempt.");
        }
        PaymentAttempt attempt = attempts.get(0);
        if (!attempt.matches(username, trainNumber, passengerName, request.journeyDate(),
                request.passengers(), travelClass, amount)) {
            throw new IllegalArgumentException("This booking session is already linked to different booking details.");
        }
        if ("SUCCESS".equals(attempt.paymentStatus()) || "CASH_SELECTED".equals(attempt.paymentStatus())) {
            if (attempt.bookingReference() == null) {
                throw new IllegalStateException("The confirmed booking could not be found.");
            }
            return paymentResponse(findByPnr(attempt.bookingReference()), attempt.paymentMethod(),
                    attempt.paymentStatus(), "This booking was already confirmed.");
        }

        if (request.simulateFailure() && !"CASH".equals(paymentMethod)) {
            jdbcTemplate.update("""
                    UPDATE booking_payments SET payment_method = ?, payment_status = 'FAILED',
                        booking_reference = NULL, updated_at = CURRENT_TIMESTAMP
                    WHERE idempotency_key = ?
                    """, paymentMethod, idempotencyKey);
            return Map.of(
                    "success", false,
                    "paymentMethod", paymentMethod,
                    "paymentStatus", "FAILED",
                    "message", "Demo payment was declined. Your booking was not created. Check the details and retry."
            );
        }

        jdbcTemplate.update("""
                UPDATE booking_payments SET payment_method = ?, payment_status = 'PENDING',
                    booking_reference = NULL, updated_at = CURRENT_TIMESTAMP
                WHERE idempotency_key = ?
                """, paymentMethod, idempotencyKey);

        Reservation reservation = book(trainNumber, username, passengerName, request.passengers(),
                request.journeyDate(), travelClass);
        String paymentStatus = "CASH".equals(paymentMethod) ? "CASH_SELECTED" : "SUCCESS";
        int updatedRows = jdbcTemplate.update("""
                UPDATE booking_payments SET payment_status = ?, booking_reference = ?,
                    updated_at = CURRENT_TIMESTAMP WHERE idempotency_key = ?
                """, paymentStatus, reservation.pnr, idempotencyKey);
        if (updatedRows != 1) {
            throw new IllegalStateException("Payment status could not be recorded.");
        }

        String message = "CASH".equals(paymentMethod)
                ? "Cash payment selected for this demo booking."
                : "Demo payment successful. Your booking is confirmed.";
        return paymentResponse(reservation, paymentMethod, paymentStatus, message);
    }

    private Map<String, Object> paymentResponse(
            Reservation reservation, String paymentMethod, String paymentStatus, String message) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", message);
        response.put("pnr", reservation.pnr);
        response.put("trainNumber", reservation.trainNumber);
        response.put("trainName", reservation.trainName);
        response.put("journeyDate", reservation.journeyDate.toString());
        response.put("passengerName", reservation.passengerName);
        response.put("passengerCount", reservation.passengerCount);
        response.put("paymentMethod", paymentMethod);
        response.put("paymentStatus", paymentStatus);
        response.put("fare", reservation.fare);
        response.put("totalFare", reservation.fare * reservation.passengerCount);
        response.put("travelClass", reservation.travelClass);
        response.put("status", reservation.status);
        response.put("seats", java.util.Arrays.stream(reservation.seats).boxed().toList());
        return response;
    }

    private void ensureBookingPaymentsTable() {
        jdbcTemplate.execute("""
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
                )
                """);
    }

    private record PaymentAttempt(
            String username,
            String trainNumber,
            String passengerName,
            LocalDate journeyDate,
            int passengerCount,
            String travelClass,
            String paymentMethod,
            String paymentStatus,
            int amount,
            String bookingReference) {
        private boolean matches(String username, String trainNumber, String passengerName,
                                LocalDate journeyDate, int passengerCount, String travelClass, int amount) {
            return Objects.equals(this.username, username)
                    && Objects.equals(this.trainNumber, trainNumber)
                    && Objects.equals(this.passengerName, passengerName)
                    && Objects.equals(this.journeyDate, journeyDate)
                    && this.passengerCount == passengerCount
                    && Objects.equals(this.travelClass, travelClass)
                    && this.amount == amount;
        }
    }

    private void ensureBookingsTable() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS bookings (
                    id BIGINT PRIMARY KEY AUTO_INCREMENT,
                    booking_reference VARCHAR(20) NOT NULL UNIQUE,
                    train_number VARCHAR(20) NOT NULL,
                    train_name VARCHAR(100) NOT NULL,
                    username VARCHAR(120) NOT NULL,
                    passenger_name VARCHAR(120) NOT NULL,
                    journey_date DATE NOT NULL,
                    passenger_count INT NOT NULL,
                    travel_class VARCHAR(40) NOT NULL,
                    fare DECIMAL(10, 2) NOT NULL,
                    seats VARCHAR(120),
                    status VARCHAR(20) NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
                """);
    }

    private String formatSeats(int[] seats) {
        if (seats == null || seats.length == 0) return "";
        return java.util.Arrays.stream(seats).mapToObj(String::valueOf).collect(java.util.stream.Collectors.joining(","));
    }

    private int[] parseSeats(String seats) {
        if (seats == null || seats.isBlank()) return new int[0];
        return java.util.Arrays.stream(seats.split(",")).mapToInt(Integer::parseInt).toArray();
    }

    public static int calculateFare(int baseFare, String travelClass) {
        return switch (normalizeClass(travelClass)) {
            case "AC First Class" -> Math.round(baseFare * 1.8f);
            case "AC 2 Tier" -> Math.round(baseFare * 1.35f);
            case "Sleeper" -> Math.round(baseFare * 0.55f);
            default -> baseFare;
        };
    }

    private static String normalizeClass(String travelClass) {
        return travelClass == null || travelClass.isBlank() ? "All Classes" : travelClass;
    }

    public synchronized Reservation cancel(String pnr, String username) {
        Reservation reservation = bookings.find(candidate -> candidate.pnr.equals(pnr));
        if (reservation == null || !"CONFIRMED".equals(reservation.status)
                || !reservation.username.equals(username)) {
            throw new IllegalArgumentException("Confirmed PNR not found: " + pnr);
        }
        TrainState train = findTrain(reservation.trainNumber);
        train.reservations.remove(reservation);
        bookings.remove(candidate -> candidate.pnr.equals(pnr));
        for (int seat : reservation.seats) {
            train.seats[seat - 1] = false;
        }
        reservation.status = "CANCELLED";
        ensureBookingsTable();
        jdbcTemplate.update("UPDATE bookings SET status = 'CANCELLED' WHERE booking_reference = ? AND username = ?", pnr, username);
        cancellationStack.push(reservation);
        promoteWaitingPassenger(train);
        return reservation;
    }

    public Reservation findByPnr(String pnr) {
        ensureBookingsTable();

        Reservation inMemoryReservation = bookings.find(candidate -> candidate.pnr.equals(pnr));
        if (inMemoryReservation != null) {
            return inMemoryReservation;
        }

        List<Reservation> results = jdbcTemplate.query("""
                SELECT booking_reference, train_number, train_name, fare, travel_class,
                       username, passenger_name, passenger_count, journey_date, seats, status
                FROM bookings WHERE booking_reference = ?
                """, (resultSet, rowNumber) -> new Reservation(
                resultSet.getString("booking_reference"),
                resultSet.getString("train_number"),
                resultSet.getString("train_name"),
                resultSet.getInt("fare"),
                resultSet.getString("travel_class"),
                resultSet.getString("username"),
                resultSet.getString("passenger_name"),
                resultSet.getInt("passenger_count"),
                resultSet.getDate("journey_date").toLocalDate(),
                parseSeats(resultSet.getString("seats")),
                resultSet.getString("status")), pnr);

        if (results.isEmpty()) {
            throw new IllegalArgumentException("PNR not found: " + pnr);
        }

        Reservation reservation = results.get(0);
        if (bookings.find(existing -> existing.pnr.equals(reservation.pnr)) == null) {
            bookings.add(reservation);
        }
        return reservation;
    }

    public List<Map<String, Object>> search(String query) {
        List<TrainState> sorted = mergeSort(trains.toList());
        List<Map<String, Object>> results = new ArrayList<>();
        for (TrainState train : sorted) { // Linear search over train names and numbers.
            if (train.trainNumber.contains(query) || train.trainName.toLowerCase().contains(query.toLowerCase())) {
                results.add(trainSummary(train));
            }
        }
        return results;
    }

   public List<Map<String, Object>> searchTrains(
        String from,
        String to,
        int passengerCount,
        String travelClass) {

    List<Map<String, Object>> results = new ArrayList<>();
    String searchFrom = normalizeStationName(from);
    String searchTo = normalizeStationName(to);

    for (TrainState train : trains.toList()) {
        String trainFrom = normalizeStationName(train.sourceStation);
        String trainTo = normalizeStationName(train.destinationStation);

        if (trainFrom.equals(searchFrom)
                && trainTo.equals(searchTo)
                && availableSeats(train.seats) >= passengerCount) {

            Map<String, Object> summary = new LinkedHashMap<>();

            summary.put("trainNumber", train.trainNumber);
            summary.put("trainName", train.trainName);
            summary.put("departure", train.departure);
            summary.put("arrival", train.arrival);
            summary.put("durationMinutes", train.durationMinutes);
            summary.put("fare", calculateFare(train.fare, travelClass));
            summary.put("fares", fareOptions(train.fare));
            summary.put("availableSeats", availableSeats(train.seats));

            results.add(summary);
        }
    }

    if (!results.isEmpty()) {
        return results;
    }

    try {
        RailwayGraph.ShortestRoute shortestRoute = railwayGraph.findShortestRoute(searchFrom, searchTo);
        if (!shortestRoute.path().isEmpty()) {
            Map<String, Object> suggestion = new LinkedHashMap<>();
            suggestion.put("routeType", "graph");
            suggestion.put("suggestedRoute", shortestRoute.path());
            suggestion.put("totalDistance", shortestRoute.totalDistance());
            suggestion.put("found", true);
            suggestion.put("algorithm", "Dijkstra's Algorithm");
            results.add(suggestion);
        }
    } catch (IllegalArgumentException ignored) {
        // No route suggestion is available when either station is unknown.
    }

    return results;
}

    public Map<String, Object> findSortedTrain(String trainNumber) {
        List<TrainState> sorted = mergeSort(trains.toList());
        int low = 0;
        int high = sorted.size() - 1;
        while (low <= high) { // Binary search over merge-sorted train numbers.
            int middle = (low + high) / 2;
            int comparison = sorted.get(middle).trainNumber.compareTo(trainNumber);
            if (comparison == 0) {
                return trainSummary(sorted.get(middle));
            }
            if (comparison < 0) {
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        throw new IllegalArgumentException("Train not found: " + trainNumber);
    }

    public Map<String, Object> findShortestRoute(String from, String to) {
        String searchFrom = normalizeStationName(from);
        String searchTo = normalizeStationName(to);

        if (searchFrom.isBlank() || searchTo.isBlank()) {
            throw new IllegalArgumentException("From and To stations are required");
        }

        if (searchFrom.equalsIgnoreCase(searchTo)) {
            return Map.of(
                    "from", searchFrom,
                    "to", searchTo,
                    "route", List.of(searchFrom),
                    "totalDistance", 0,
                    "found", true,
                    "algorithm", "Dijkstra's Algorithm"
            );
        }

        try {
            RailwayGraph.ShortestRoute shortestRoute = railwayGraph.findShortestRoute(searchFrom, searchTo);
            return Map.of(
                    "from", searchFrom,
                    "to", searchTo,
                    "route", shortestRoute.path(),
                    "totalDistance", shortestRoute.totalDistance(),
                    "found", !shortestRoute.path().isEmpty(),
                    "algorithm", "Dijkstra's Algorithm"
            );
        } catch (IllegalArgumentException exception) {
            return Map.of(
                    "from", searchFrom,
                    "to", searchTo,
                    "route", List.of(),
                    "totalDistance", 0,
                    "found", false,
                    "algorithm", "Dijkstra's Algorithm",
                    "message", exception.getMessage()
            );
        }
    }

    public Map<String, Object> algorithmStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("structures", List.of("Array", "Linked List", "Queue", "Stack", "Hashing", "Greedy"));
        status.put("confirmedReservations", bookings.size());
        status.put("cancellationHistory", cancellationStack.size());
        status.put("waitingPassengers", trains.toList().stream().mapToInt(train -> train.waitingList.size()).sum());
        status.put("managedTrains", trains.size());
        status.put("managedStations", stations.size());
        status.put("managedPassengers", passengers.size());
        status.put("dataStructure", "Custom singly linked lists for trains, stations, passengers, and bookings");
        status.put("seatAllocation", "Greedy contiguous allocation");
        status.put("sorting", "Merge sort");
        return status;
    }

    private int[] allocateSeatsGreedily(boolean[] seats, int count) {
        for (int start = 0; start <= seats.length - count; start++) {
            boolean blockAvailable = true;
            for (int offset = 0; offset < count; offset++) {
                if (seats[start + offset]) {
                    blockAvailable = false;
                    break;
                }
            }
            if (blockAvailable) {
                int[] allocation = new int[count];
                for (int offset = 0; offset < count; offset++) {
                    seats[start + offset] = true;
                    allocation[offset] = start + offset + 1;
                }
                return allocation;
            }
        }
        return new int[0];
    }

    private void promoteWaitingPassenger(TrainState train) {
        Reservation waiting = train.waitingList.peek();
        if (waiting == null) {
            return;
        }
        int[] seats = allocateSeatsGreedily(train.seats, waiting.passengerCount);
        if (seats.length == 0) {
            return;
        }
        train.waitingList.poll();
        waiting.seats = seats;
        waiting.status = "CONFIRMED";
        train.reservations.add(waiting);
        bookings.add(waiting);
    }

    private List<TrainState> mergeSort(List<TrainState> source) {
        if (source.size() < 2) {
            return source;
        }
        int middle = source.size() / 2;
        List<TrainState> left = mergeSort(new ArrayList<>(source.subList(0, middle)));
        List<TrainState> right = mergeSort(new ArrayList<>(source.subList(middle, source.size())));
        List<TrainState> merged = new ArrayList<>();
        int leftIndex = 0;
        int rightIndex = 0;
        while (leftIndex < left.size() && rightIndex < right.size()) {
            if (left.get(leftIndex).trainNumber.compareTo(right.get(rightIndex).trainNumber) <= 0) {
                merged.add(left.get(leftIndex++));
            } else {
                merged.add(right.get(rightIndex++));
            }
        }
        merged.addAll(left.subList(leftIndex, left.size()));
        merged.addAll(right.subList(rightIndex, right.size()));
        return merged;
    }

    private Map<String, Object> trainSummary(TrainState train) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("trainNumber", train.trainNumber);
        summary.put("trainName", train.trainName);
        summary.put("availableSeats", availableSeats(train.seats));
        summary.put("fare", train.fare);
        summary.put("waitingPassengers", train.waitingList.size());
        return summary;
    }

    private int availableSeats(boolean[] seats) {
        int available = 0;
        for (boolean occupied : seats) {
            if (!occupied) {
                available++;
            }
        }
        return available;
    }

    private String normalizeStationName(String station) {
        if (station == null) {
            return "";
        }
        String normalized = station.trim();
        if (normalized.isEmpty()) {
            return "";
        }
        return normalized.equalsIgnoreCase("Bangalore") ? "Bengaluru" : normalized;
    }

    private RailwayGraph buildRailwayGraph() {
        RailwayGraph graph = new RailwayGraph();
        graph.addStation("New Delhi");
        graph.addStation("Mumbai Central");
        graph.addStation("Bengaluru");
        graph.addStation("Jabalpur");
        graph.addStation("Chennai");
        graph.addStation("Hyderabad");
        graph.addStation("Jaipur");
        graph.addStation("Lucknow");
        graph.addStation("Howrah");
        graph.addStation("Patna");
        graph.addStation("Pune");
        graph.addStation("Ahmedabad");
        graph.addStation("Chandigarh");
        graph.addStation("Amritsar");

        graph.addRoute("Bengaluru", "Jabalpur", 1250);
        graph.addRoute("Bengaluru", "Hyderabad", 500);
        graph.addRoute("Bengaluru", "Chennai", 350);
        graph.addRoute("Hyderabad", "Jabalpur", 700);
        graph.addRoute("Mumbai Central", "Ahmedabad", 490);
        graph.addRoute("Mumbai Central", "Pune", 190);
        graph.addRoute("New Delhi", "Jaipur", 280);
        graph.addRoute("New Delhi", "Lucknow", 470);
        graph.addRoute("New Delhi", "Chandigarh", 245);
        graph.addRoute("New Delhi", "Amritsar", 450);
        graph.addRoute("New Delhi", "Mumbai Central", 1385);
        graph.addRoute("New Delhi", "Bengaluru", 1750);
        graph.addRoute("New Delhi", "Hyderabad", 1430);
        graph.addRoute("New Delhi", "Chennai", 2170);
        graph.addRoute("New Delhi", "Patna", 760);
        graph.addRoute("New Delhi", "Howrah", 1450);
        graph.addRoute("New Delhi", "Ahmedabad", 780);
        graph.addRoute("New Delhi", "Jabalpur", 700);
        graph.addRoute("Jabalpur", "Patna", 570);
        graph.addRoute("Patna", "Howrah", 550);
        graph.addRoute("Mumbai Central", "New Delhi", 1385);
        graph.addRoute("Mumbai Central", "Jabalpur", 1040);
        graph.addRoute("Hyderabad", "Patna", 1200);
        graph.addRoute("Hyderabad", "Ahmedabad", 980);
        graph.addRoute("Pune", "Ahmedabad", 480);
        graph.addRoute("Jaipur", "Ahmedabad", 470);
        graph.addRoute("Lucknow", "Patna", 450);
        graph.addRoute("Lucknow", "Jabalpur", 500);
        graph.addRoute("Chandigarh", "Amritsar", 230);
        graph.addRoute("Jaipur", "Chandigarh", 520);
        return graph;
    }

    private Map<String, Integer> fareOptions(int baseFare) {
        Map<String, Integer> fares = new LinkedHashMap<>();
        fares.put("AC First Class", calculateFare(baseFare, "AC First Class"));
        fares.put("AC 2 Tier", calculateFare(baseFare, "AC 2 Tier"));
        fares.put("Sleeper", calculateFare(baseFare, "Sleeper"));
        fares.put("All Classes", baseFare);
        return fares;
    }

    public TrainState findTrainInTree(String trainNumber) {
        return railwayTree.search(trainNumber);
    }

    public List<TrainState> findTrainsInSortedOrder() {
        return railwayTree.inorderTraversal();
    }

    private TrainState findTrain(String trainNumber) {
        return trains.find(train -> train.trainNumber.equals(trainNumber));
    }

    private void addStation(String name) {
        if (stations.find(station -> station.name.equalsIgnoreCase(name)) == null) {
            stations.add(new Station(name));
        }
    }

    private void addPassenger(String username, String name) {
        if (passengers.find(passenger -> passenger.username.equals(username)
                && passenger.name.equalsIgnoreCase(name)) == null) {
            passengers.add(new Passenger(username, name));
        }
    }

    static class TrainState {
        final String trainNumber;
        private final String trainName;
        private final String sourceStation;
        private final String destinationStation;
        private final String departure;
        private final String arrival;
        private final int durationMinutes;
        private final boolean[] seats;
        private final int fare;
        private final ReservationLinkedList reservations = new ReservationLinkedList();
        private final Queue<Reservation> waitingList = new ArrayDeque<>();

        TrainState(String trainNumber, String trainName, String sourceStation, String destinationStation,
                           String departure, String arrival, int durationMinutes, int seatCount, int fare) {
            this.trainNumber = trainNumber;
            this.trainName = trainName;
            this.sourceStation = sourceStation;
            this.destinationStation = destinationStation;
            this.departure = departure;
            this.arrival = arrival;
            this.durationMinutes = durationMinutes;
            this.seats = new boolean[seatCount];
            this.fare = fare;
        }

        public String getTrainNumber() {
            return trainNumber;
        }

        public String getTrainName() {
            return trainName;
        }

        public String getSourceStation() {
            return sourceStation;
        }

        public String getDestinationStation() {
            return destinationStation;
        }

        public String getDeparture() {
            return departure;
        }

        public String getArrival() {
            return arrival;
        }

        public int getDurationMinutes() {
            return durationMinutes;
        }

        public int getFare() {
            return fare;
        }

        public int getAvailableSeats() {
            int available = 0;
            for (boolean occupied : seats) {
                if (!occupied) {
                    available++;
                }
            }
            return available;
        }

        public int getWaitingPassengers() {
            return waitingList.size();
        }
    }

    private static class Station {
        private final String name;

        private Station(String name) {
            this.name = name;
        }
    }

    private static class Passenger {
        private final String username;
        private final String name;

        private Passenger(String username, String name) {
            this.username = username;
            this.name = name;
        }
    }

    private static class ReservationLinkedList {
        private Node head;
        private void add(Reservation reservation) {
            Node node = new Node(reservation);
            if (head == null) {
                head = node;
                return;
            }
            Node current = head;
            while (current.next != null) {
                current = current.next;
            }
            current.next = node;
        }
        private void remove(Reservation reservation) {
            Node previous = null;
            Node current = head;
            while (current != null) {
                if (current.value == reservation) {
                    if (previous == null) {
                        head = current.next;
                    } else {
                        previous.next = current.next;
                    }
                    return;
                }
                previous = current;
                current = current.next;
            }
        }
    }

    private static class Node {
        private final Reservation value;
        private Node next;
        private Node(Reservation value) {
            this.value = value;
        }
    }
}
