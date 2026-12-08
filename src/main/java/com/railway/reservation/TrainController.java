package com.railway.reservation;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trains")
public class TrainController {
    private final ReservationService reservationService;

    public TrainController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @GetMapping("/search")
    public ResponseEntity<List<Map<String, Object>>> search(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam String date,
            @RequestParam(defaultValue = "1") int passengers,
            @RequestParam(defaultValue = "All Classes") String travelClass) {
        if (from.isBlank() || to.isBlank() || from.equalsIgnoreCase(to)) {
            return ResponseEntity.badRequest().build();
        }

        return ResponseEntity.ok(reservationService.searchTrains(from, to, passengers, travelClass));
    }

    @GetMapping("/shortest-route")
    public ResponseEntity<Map<String, Object>> shortestRoute(
            @RequestParam String from,
            @RequestParam String to) {
        if (from == null || to == null || from.isBlank() || to.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "found", false,
                    "route", List.of(),
                    "totalDistance", 0,
                    "algorithm", "Dijkstra's Algorithm",
                    "message", "From and To stations are required"
            ));
        }

        Map<String, Object> response = reservationService.findShortestRoute(from, to);
        boolean found = Boolean.TRUE.equals(response.get("found"));
        if (!found) {
            return ResponseEntity.ok(response);
        }
        return ResponseEntity.ok(response);
    }

    @GetMapping("/tree/search")
    public ResponseEntity<Map<String, Object>> searchInTree(@RequestParam String trainNumber) {
        if (trainNumber == null || trainNumber.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                    "error", "Train number is required"
            ));
        }

        ReservationService.TrainState train = reservationService.findTrainInTree(trainNumber.trim());
        if (train == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "error", "Train not found: " + trainNumber
            ));
        }

        return ResponseEntity.ok(toTrainResponse(train));
    }

    @GetMapping("/tree/sorted")
    public List<Map<String, Object>> sortedTreeTrains() {
        return reservationService.findTrainsInSortedOrder().stream()
                .map(this::toTrainResponse)
                .toList();
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "online", "date", LocalDate.now().toString());
    }

    private Map<String, Object> toTrainResponse(ReservationService.TrainState train) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("trainNumber", train.getTrainNumber());
        response.put("trainName", train.getTrainName());
        response.put("sourceStation", train.getSourceStation());
        response.put("destinationStation", train.getDestinationStation());
        response.put("departure", train.getDeparture());
        response.put("arrival", train.getArrival());
        response.put("durationMinutes", train.getDurationMinutes());
        response.put("availableSeats", train.getAvailableSeats());
        response.put("fare", train.getFare());
        Map<String, Integer> fares = new LinkedHashMap<>();
        fares.put("AC First Class", ReservationService.calculateFare(train.getFare(), "AC First Class"));
        fares.put("AC 2 Tier", ReservationService.calculateFare(train.getFare(), "AC 2 Tier"));
        fares.put("Sleeper", ReservationService.calculateFare(train.getFare(), "Sleeper"));
        fares.put("All Classes", train.getFare());
        response.put("fares", fares);
        response.put("waitingPassengers", train.getWaitingPassengers());
        return response;
    }
}
