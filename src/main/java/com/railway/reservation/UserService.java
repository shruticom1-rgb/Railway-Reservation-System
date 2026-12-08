package com.railway.reservation;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;

@Service
public class UserService {
    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public UserService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void signup(String username, String password, String fullName, String email, String mobile) {
        ensureCompatibleUsersTable();

        String normalizedUsername = normalizeUsername(username);
        String normalizedPassword = password == null ? "" : password.trim();
        String normalizedEmail = normalizeEmail(email);
        String normalizedFullName = normalizeName(fullName);
        String normalizedMobile = normalizeMobile(mobile);

        if (normalizedUsername.isBlank()) {
            if (normalizedEmail.isBlank()) {
                throw new IllegalArgumentException("Username is required.");
            }
            normalizedUsername = normalizedEmail;
        }
        if (normalizedEmail.isBlank()) {
            normalizedEmail = generateFallbackEmail(normalizedUsername);
        }
        if (normalizedPassword.isBlank()) {
            throw new IllegalArgumentException("Password is required.");
        }
        String encodedPassword = passwordEncoder.encode(normalizedPassword);

        if (hasUsernameColumn()) {
            Integer existingUsers = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM users WHERE LOWER(username) = LOWER(?) OR LOWER(email) = LOWER(?)",
                    Integer.class,
                    normalizedUsername,
                    normalizedEmail
            );
            if (existingUsers != null && existingUsers > 0) {
                throw new IllegalArgumentException("Username or email already exists.");
            }

            String displayName = normalizedFullName.isBlank() ? normalizedUsername : normalizedFullName;
            jdbcTemplate.update(
                    "INSERT INTO users (name, username, password, full_name, email, mobile) VALUES (?, ?, ?, ?, ?, ?)",
                    displayName,
                    normalizedUsername,
                    encodedPassword,
                    normalizedFullName,
                    normalizedEmail,
                    normalizedMobile
            );
            return;
        }

        Integer existingUsers = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE LOWER(email) = LOWER(?) OR LOWER(name) = LOWER(?)",
                Integer.class,
                normalizedEmail,
                normalizedUsername
        );
        if (existingUsers != null && existingUsers > 0) {
            throw new IllegalArgumentException("Username or email already exists.");
        }

        jdbcTemplate.update(
                "INSERT INTO users (name, email, phone, password) VALUES (?, ?, ?, ?)",
                normalizedFullName.isBlank() ? normalizedUsername : normalizedFullName,
                normalizedEmail,
                normalizedMobile,
                encodedPassword
        );
    }

    public boolean login(String identifier, String password) {
        return authenticate(identifier, password).isPresent();
    }

    public Optional<String> authenticate(String identifier, String password) {
        ensureCompatibleUsersTable();

        String normalizedIdentifier = normalizeUsername(identifier);
        String normalizedPassword = password == null ? "" : password.trim();

        if (normalizedIdentifier.isBlank() || normalizedPassword.isBlank()) {
            return Optional.empty();
        }

        boolean emailIdentifier = normalizedIdentifier.contains("@");
        String lookupSql = emailIdentifier
                ? "SELECT username, email, password FROM users WHERE LOWER(email) = LOWER(?)"
                : "SELECT username, email, password FROM users WHERE LOWER(username) = LOWER(?)";
        List<UserCredential> matches = jdbcTemplate.query(
                lookupSql,
                (resultSet, rowNumber) -> new UserCredential(
                        resultSet.getString("username"),
                        resultSet.getString("email"),
                        resultSet.getString("password")),
                normalizedIdentifier
        );

        if (matches.size() != 1) {
            return Optional.empty();
        }

        UserCredential credential = matches.get(0);
        if (credential.username() == null || credential.username().isBlank()) {
            return Optional.empty();
        }

        if (isBcryptHash(credential.password())) {
            return passwordEncoder.matches(normalizedPassword, credential.password())
                    ? Optional.of(credential.username())
                    : Optional.empty();
        }

        if (!MessageDigest.isEqual(
                normalizedPassword.getBytes(StandardCharsets.UTF_8),
                credential.password().getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }

        String upgradedPassword = passwordEncoder.encode(normalizedPassword);
        int updatedRows = jdbcTemplate.update(
                "UPDATE users SET password = ? WHERE email = ? AND username = ? AND password = ?",
                upgradedPassword,
                credential.email(),
                credential.username(),
                credential.password()
        );
        return updatedRows == 1 ? Optional.of(credential.username()) : Optional.empty();
    }

    private boolean isBcryptHash(String password) {
        return password != null && (password.startsWith("$2a$")
                || password.startsWith("$2b$") || password.startsWith("$2y$"));
    }

    private record UserCredential(String username, String email, String password) { }

    private void ensureCompatibleUsersTable() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    user_id BIGINT PRIMARY KEY AUTO_INCREMENT,
                    name VARCHAR(100) NOT NULL,
                    email VARCHAR(100) NOT NULL UNIQUE,
                    phone VARCHAR(15) DEFAULT NULL,
                    password VARCHAR(255) NOT NULL
                )
                """);

        if (!hasColumn("username")) {
            jdbcTemplate.execute("ALTER TABLE users ADD COLUMN username VARCHAR(120) NULL");
            jdbcTemplate.execute("UPDATE users SET username = email WHERE username IS NULL OR username = ''");
        }
        if (!hasColumn("full_name")) {
            jdbcTemplate.execute("ALTER TABLE users ADD COLUMN full_name VARCHAR(150) NULL");
            jdbcTemplate.execute("UPDATE users SET full_name = name WHERE full_name IS NULL OR full_name = ''");
        }
        if (!hasColumn("mobile")) {
            jdbcTemplate.execute("ALTER TABLE users ADD COLUMN mobile VARCHAR(20) NULL");
            jdbcTemplate.execute("UPDATE users SET mobile = phone WHERE mobile IS NULL OR mobile = ''");
        }
        if (!hasColumn("created_at")) {
            jdbcTemplate.execute("ALTER TABLE users ADD COLUMN created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP");
        }
    }

    private boolean hasColumn(String columnName) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = ?",
                Integer.class,
                columnName
        );
        return count != null && count > 0;
    }

    private boolean hasUsernameColumn() {
        return hasColumn("username");
    }

    private String generateFallbackEmail(String username) {
        String base = (username == null || username.isBlank()) ? "railway-user" : username.trim();
        String safeBase = base.replaceAll("[^a-zA-Z0-9._-]", "-").replaceAll("-+", "-");
        return safeBase + "+" + System.currentTimeMillis() + "@railway.local";
    }

    private String normalizeUsername(String username) {
        return username == null ? "" : username.trim();
    }

    private String normalizeName(String fullName) {
        if (fullName == null) {
            return "";
        }
        return fullName.trim();
    }

    private String normalizeEmail(String email) {
        if (email == null) {
            return "";
        }
        return email.trim();
    }

    private String normalizeMobile(String mobile) {
        if (mobile == null) {
            return "";
        }
        return mobile.trim();
    }
}
