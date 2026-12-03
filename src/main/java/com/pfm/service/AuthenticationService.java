package com.pfm.service;

import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Role;
import com.pfm.model.User;
import com.pfm.util.PasswordUtil;

import java.util.Locale;
import java.util.Objects;

/**
 * Authenticates existing accounts and registers accounts with salted PBKDF2 password hashes.
 */
public class AuthenticationService {

    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password";
    // Pre-encoded valid-format dummy hash (16-byte salt, 32-byte key, 600,000 iterations)
    // used to equalize PBKDF2 work on unknown-account attempts without runtime hashing overhead.
    private static final String DUMMY_HASH =
            "pbkdf2_sha256:v1:600000:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

    private final UserDao userDao;

    public AuthenticationService() {
        this(new UserDao());
    }

    public AuthenticationService(UserDao userDao) {
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
    }

    /**
     * Public registration: always creates a standard {@link Role#USER} account with a salted PBKDF2 hash.
     *
     * @throws IllegalArgumentException if any required field is null or blank
     */
    public AppUser register(String name, String email, String rawPassword) {
        return createAndSaveUser(name, email, rawPassword, Role.USER);
    }

    /**
     * Public registration overload accepting a requested role; any non-{@link Role#USER} role
     * is rejected to prevent privilege escalation by untrusted callers.
     *
     * @throws IllegalArgumentException    if any required field is null or blank
     * @throws UnauthorizedAccessException if a privileged role ({@code ADMIN} or {@code ADVISOR}) is requested
     */
    public AppUser register(String name, String email, String rawPassword, Role role) {
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
        if (role != Role.USER) {
            throw new UnauthorizedAccessException(
                    "Public registration only permits USER accounts");
        }
        return register(name, email, rawPassword);
    }

    /**
     * Privileged account creation restricted to callers holding {@code MANAGE_USERS} permission.
     *
     * @throws UnauthorizedAccessException if {@code actor} is null or lacks {@code MANAGE_USERS}
     * @throws IllegalArgumentException    if any required field is null or blank
     */
    public AppUser createAccount(AppUser actor, String name, String email, String rawPassword, Role role) {
        if (actor == null) {
            throw new UnauthorizedAccessException("Authenticated admin is required");
        }
        AccessControl.require(actor, "MANAGE_USERS");
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
        return createAndSaveUser(name, email, rawPassword, role);
    }

    private AppUser createAndSaveUser(String name, String email, String rawPassword, Role role) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required");
        }
        String normalizedEmail = normalizeEmail(email);
        String passwordHash = PasswordUtil.hashPassword(rawPassword);
        String trimmedName = name.trim();

        AppUser user = switch (role) {
            case ADMIN -> new Admin(0, trimmedName, normalizedEmail, passwordHash);
            case ADVISOR -> new FinancialAdvisor(0, trimmedName, normalizedEmail, passwordHash);
            case USER -> new User(0, trimmedName, normalizedEmail, passwordHash);
        };

        userDao.save(user);
        return user;
    }

    /**
     * Verifies credentials against the stored password hash and returns the authenticated account.
     *
     * @throws IllegalArgumentException    if email or password is null or blank
     * @throws UnauthorizedAccessException if credentials are invalid or stored hash is malformed
     */
    public AppUser authenticate(String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password is required");
        }

        AppUser user = userDao.findByEmail(normalizedEmail);
        if (user == null) {
            PasswordUtil.verifyPassword(password, DUMMY_HASH);
            throw new UnauthorizedAccessException(INVALID_CREDENTIALS_MESSAGE);
        }

        if (!PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
            throw new UnauthorizedAccessException(INVALID_CREDENTIALS_MESSAGE);
        }

        return user;
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
