package com.railway.reservation;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/signup")
    public ResponseEntity<Map<String, Object>> signup(@RequestBody Map<String, String> body) {
        try {
            userService.signup(
                    body.getOrDefault("username", ""),
                    body.getOrDefault("password", ""),
                    body.getOrDefault("fullName", ""),
                    body.getOrDefault("email", ""),
                    body.getOrDefault("mobile", "")
            );
            return ResponseEntity.ok(Map.of("success", true, "message", "Account created successfully."));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", exception.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        String username = body.getOrDefault("username", "");
        String password = body.getOrDefault("password", "");

        Optional<String> authenticatedUsername = userService.authenticate(username, password);
        if (authenticatedUsername.isPresent()) {
            return ResponseEntity.ok(Map.of("success", true, "message", "Login successful.",
                    "username", authenticatedUsername.get()));
        }

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(Map.of("success", false, "message", "Invalid credentials."));
    }
}
