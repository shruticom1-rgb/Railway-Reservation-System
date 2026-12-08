package com.railway.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReservationPaymentIntegrationTest {
    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void cardFailureDoesNotCreatePnrAndRetryCreatesOnlyOneBooking() {
        String username = uniqueUsername();
        String idempotencyKey = UUID.randomUUID().toString();

        ResponseEntity<Map> failed = submitPayment(request(username, idempotencyKey, "CARD", true, true));

        assertThat(failed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(failed.getBody().get("success")).isEqualTo(false);
        assertThat(failed.getBody().get("paymentStatus")).isEqualTo("FAILED");
        assertThat(failed.getBody()).doesNotContainKey("pnr");
        assertThat(bookingCount(username)).isZero();
        assertThat(paymentStatus(idempotencyKey)).isEqualTo("FAILED");

        ResponseEntity<Map> successfulRetry = submitPayment(request(username, idempotencyKey, "CARD", true, false));
        String pnr = (String) successfulRetry.getBody().get("pnr");

        assertThat(successfulRetry.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(successfulRetry.getBody().get("success")).isEqualTo(true);
        assertThat(successfulRetry.getBody().get("paymentStatus")).isEqualTo("SUCCESS");
        assertThat(pnr).startsWith("RLY");
        assertThat(bookingCount(username)).isEqualTo(1);

        ResponseEntity<Map> duplicateRequest = submitPayment(request(username, idempotencyKey, "CARD", true, false));
        assertThat(duplicateRequest.getBody().get("pnr")).isEqualTo(pnr);
        assertThat(bookingCount(username)).isEqualTo(1);

        ResponseEntity<Map> pnrStatus = restTemplate.getForEntity("/api/reservations/pnr/{pnr}", Map.class, pnr);
        assertThat(pnrStatus.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(pnrStatus.getBody().get("pnr")).isEqualTo(pnr);
    }

    @Test
    void upiPaymentCreatesConfirmedBooking() {
        String username = uniqueUsername();
        ResponseEntity<Map> response = submitPayment(
                request(username, UUID.randomUUID().toString(), "UPI", true, false));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("success")).isEqualTo(true);
        assertThat(response.getBody().get("paymentMethod")).isEqualTo("UPI");
        assertThat(response.getBody().get("paymentStatus")).isEqualTo("SUCCESS");
        assertThat(bookingCount(username)).isEqualTo(1);
    }

    @Test
    void cashConfirmationCreatesBookingAndCanBeReplayed() {
        String username = uniqueUsername();
        String idempotencyKey = UUID.randomUUID().toString();
        Map<String, Object> request = request(username, idempotencyKey, "CASH", false, false);

        ResponseEntity<Map> response = submitPayment(request);
        ResponseEntity<Map> replay = submitPayment(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("paymentStatus")).isEqualTo("CASH_SELECTED");
        assertThat(replay.getBody().get("pnr")).isEqualTo(response.getBody().get("pnr"));
        assertThat(bookingCount(username)).isEqualTo(1);
    }

    @Test
    void invalidPaymentDetailsAndMissingPassengerAreRejected() {
        String username = uniqueUsername();
        Map<String, Object> invalidPayment = request(username, UUID.randomUUID().toString(), "UPI", false, false);

        ResponseEntity<Map> invalidResponse = submitPayment(invalidPayment);
        Map<String, Object> missingPassenger = request(username, UUID.randomUUID().toString(), "CASH", false, false);
        missingPassenger.put("passengerName", " ");
        ResponseEntity<Map> missingPassengerResponse = submitPayment(missingPassenger);

        assertThat(invalidResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(invalidResponse.getBody().get("message")).isEqualTo(
            "Enter valid demo payment details before continuing.");
        assertThat(missingPassengerResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(missingPassengerResponse.getBody().get("message")).isEqualTo(
            "Train, account, passenger name, and journey date are required.");
        assertThat(bookingCount(username)).isZero();
    }

    private ResponseEntity<Map> submitPayment(Map<String, Object> request) {
        return restTemplate.postForEntity("/api/reservations/pay", request, Map.class);
    }

    private Map<String, Object> request(
            String username, String idempotencyKey, String method, boolean detailsValidated, boolean fail) {
        Map<String, Object> request = new HashMap<>();
        request.put("idempotencyKey", idempotencyKey);
        request.put("trainNumber", "12001");
        request.put("username", username);
        request.put("passengerName", "Demo Passenger");
        request.put("passengers", 1);
        request.put("journeyDate", LocalDate.now().plusDays(1).toString());
        request.put("travelClass", "Sleeper");
        request.put("paymentMethod", method);
        request.put("paymentDetailsValidated", detailsValidated);
        request.put("simulateFailure", fail);
        return request;
    }

    private int bookingCount(String username) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE username = ?", Integer.class, username);
    }

    private String paymentStatus(String idempotencyKey) {
        return jdbcTemplate.queryForObject(
                "SELECT payment_status FROM booking_payments WHERE idempotency_key = ?",
                String.class, idempotencyKey);
    }

    private String uniqueUsername() {
        return "paymenttest" + UUID.randomUUID().toString().replace("-", "");
    }
}