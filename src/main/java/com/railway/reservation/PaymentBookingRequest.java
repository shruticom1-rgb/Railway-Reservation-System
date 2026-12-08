package com.railway.reservation;

import java.time.LocalDate;

public record PaymentBookingRequest(
        String idempotencyKey,
        String trainNumber,
        String username,
        String passengerName,
        int passengers,
        LocalDate journeyDate,
        String travelClass,
        String paymentMethod,
        boolean paymentDetailsValidated,
        boolean simulateFailure) {
}