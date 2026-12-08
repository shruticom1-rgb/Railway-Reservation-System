package com.railway.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserControllerIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserController userController;

    @Test
    void signupAndLoginShouldWorkAgainstDatabase() {
        String username = "dbuser" + System.currentTimeMillis();

        ResponseEntity<Map> signupResponse = restTemplate.postForEntity(
                "/api/users/signup",
                Map.of("username", username, "password", "Password@123"),
                Map.class
        );

        assertThat(signupResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> loginResponse = restTemplate.postForEntity(
                "/api/users/login",
                Map.of("username", username, "password", "Password@123"),
                Map.class
        );

        assertThat(loginResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void loginShouldAcceptUsernameOrCaseInsensitiveEmailAndRejectInvalidCredentials() {
        String username = "emailuser" + System.currentTimeMillis();
        String email = username + "@example.test";
        String password = "Password@123";

        ResponseEntity<Map> signupResponse = restTemplate.postForEntity(
            "/api/users/signup",
            Map.of("username", username, "email", email, "password", password,
                "fullName", "Email User", "mobile", "5551234567"),
            Map.class
        );
        assertThat(signupResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        String storedPassword = jdbcTemplate.queryForObject(
            "SELECT password FROM users WHERE username = ?", String.class, username
        );
        assertThat(storedPassword).startsWith("$2").isNotEqualTo(password);
        assertThat(jdbcTemplate.queryForObject(
            "SELECT email FROM users WHERE username = ?", String.class, username
        )).isEqualTo(email);

        ResponseEntity<Map> usernameLogin = login(username, password);
        ResponseEntity<Map> emailLogin = login(email, password);
        ResponseEntity<Map> normalizedEmailLogin = login("  " + email.toUpperCase() + "  ", password);

        assertThat(usernameLogin.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(usernameLogin.getBody().get("username")).isEqualTo(username);
        assertThat(emailLogin.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(emailLogin.getBody().get("username")).isEqualTo(username);
        assertThat(normalizedEmailLogin.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(normalizedEmailLogin.getBody().get("username")).isEqualTo(username);

        ResponseEntity<Map<String, Object>> wrongUsernamePassword = userController.login(
            Map.of("username", username, "password", "WrongPassword@123"));
        ResponseEntity<Map<String, Object>> wrongEmailPassword = userController.login(
            Map.of("username", email, "password", "WrongPassword@123"));
        ResponseEntity<Map<String, Object>> unknownEmail = userController.login(
            Map.of("username", "missing" + email, "password", password));

        assertThat(wrongUsernamePassword.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(wrongEmailPassword.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(unknownEmail.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(wrongUsernamePassword.getBody().get("message"))
            .isEqualTo(wrongEmailPassword.getBody().get("message"));
        assertThat(wrongEmailPassword.getBody().get("message"))
            .isEqualTo(unknownEmail.getBody().get("message"));
    }

    @Test
    void legacyPlaintextPasswordShouldUpgradeAfterSuccessfulEmailLogin() {
        String username = "legacyuser" + System.currentTimeMillis();
        String email = username + "@example.test";
        String password = "LegacyPassword@123";
        jdbcTemplate.update(
                "INSERT INTO users (name, username, password, full_name, email, mobile) VALUES (?, ?, ?, ?, ?, ?)",
                username, username, password, username, email, "5551234567"
        );

        ResponseEntity<Map> loginResponse = login(email, password);

        assertThat(loginResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(loginResponse.getBody().get("username")).isEqualTo(username);
        String upgradedPassword = jdbcTemplate.queryForObject(
                "SELECT password FROM users WHERE username = ?", String.class, username
        );
        assertThat(upgradedPassword).startsWith("$2").isNotEqualTo(password);
    }

    private ResponseEntity<Map> login(String identifier, String password) {
        return restTemplate.postForEntity(
            "/api/users/login",
            Map.of("username", identifier, "password", password),
            Map.class
        );
    }

    @Test
    void pnrLookupShouldWorkFromDatabase() {
        String pnr = "RLY" + (System.currentTimeMillis() % 100000000L);
        jdbcTemplate.update("""
                INSERT INTO bookings (booking_reference, train_number, train_name, username,
                    passenger_name, journey_date, passenger_count, travel_class, fare, seats, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                pnr,
                "12001",
                "Rajdhani Express",
                "dbpnruser",
                "Test Passenger",
                LocalDate.now(),
                1,
                "Sleeper",
                1200,
                "1,2",
                "CONFIRMED"
        );

        ResponseEntity<Map> response = restTemplate.getForEntity(
                "/api/reservations/pnr/{pnr}",
                Map.class,
                pnr
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("pnr")).isEqualTo(pnr);
    }
}
