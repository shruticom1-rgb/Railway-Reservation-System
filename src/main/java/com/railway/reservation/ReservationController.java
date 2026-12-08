package com.railway.reservation;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataAccessException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping("/book")
    public Reservation book(
            @RequestParam String trainNumber,
            @RequestParam String username,
            @RequestParam String passengerName,
            @RequestParam int passengers,
            @RequestParam String journeyDate,
            @RequestParam(defaultValue = "All Classes") String travelClass) {
        try {
            return reservationService.book(trainNumber, username, passengerName, passengers, LocalDate.parse(journeyDate), travelClass);
        } catch (DataAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Booking database is unavailable. Check MySQL credentials.");
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        }
    }

    @PostMapping("/pay")
    public ResponseEntity<Map<String, Object>> payAndBook(@RequestBody PaymentBookingRequest request) {
        try {
            return ResponseEntity.ok(reservationService.processDemoPayment(request));
        } catch (DataAccessException exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "success", false,
                    "message", "Booking database is unavailable. Please try again later."));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", exception.getMessage()));
        }
    }

    @DeleteMapping("/{pnr}")
    public Reservation cancel(@PathVariable String pnr, @RequestParam String username) {
        try {
            return reservationService.cancel(pnr, username);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, exception.getMessage());
        }
    }

    @GetMapping("/pnr/{pnr}")
    public Reservation findByPnr(@PathVariable String pnr) {
        try {
            return reservationService.findByPnr(pnr);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, exception.getMessage());
        }
    }

    @GetMapping("/search")
    public List<Map<String, Object>> search(@RequestParam String query) {
        return reservationService.search(query);
    }

    @GetMapping
    public List<Reservation> bookings(@RequestParam String username) {
        try {
            return reservationService.findBookingsForUser(username);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Booking database is unavailable");
        }
    }

    @GetMapping("/train/{trainNumber}")
    public Map<String, Object> findTrain(@PathVariable String trainNumber) {
        try {
            return reservationService.findSortedTrain(trainNumber);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, exception.getMessage());
        }
    }

    @GetMapping("/algorithm-status")
    public Map<String, Object> algorithmStatus() {
        return reservationService.algorithmStatus();
    }
}
