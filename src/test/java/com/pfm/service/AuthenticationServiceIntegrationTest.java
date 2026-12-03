package com.pfm.service;

import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Role;
import com.pfm.model.User;
import com.pfm.util.DBConnectionUtil;
import com.pfm.util.PasswordUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationServiceIntegrationTest {

    private final UserDao userDao = new UserDao();
    private final AuthenticationService authService = new AuthenticationService(userDao);
    private final List<Integer> createdUserIds = new ArrayList<>();

    @BeforeAll
    static void verifyTestDatabase() throws SQLException {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            assertEquals("pfm_test_db", conn.getCatalog(),
                    "Tests must execute against pfm_test_db only");
        }
    }

    @AfterEach
    void cleanUp() {
        for (Integer uid : createdUserIds) {
            userDao.delete(uid);
        }
        createdUserIds.clear();
    }

    @Test
    void authenticate_correctCredentials_succeedsAndPreservesPasswordHash() {
        String email = uniqueEmail("valid");
        String rawPassword = "UserPass#2026";
        AppUser created = registerTracked("Valid User", email, rawPassword, Role.USER);

        assertNotEquals(rawPassword, created.getPasswordHash());
        assertTrue(PasswordUtil.verifyPassword(rawPassword, created.getPasswordHash()));

        AppUser authenticated = authService.authenticate("  " + email.toUpperCase() + "  ", rawPassword);

        assertEquals(created.getId(), authenticated.getId());
        assertEquals(email, authenticated.getEmail());
        assertEquals(Role.USER, authenticated.getRole());
        assertInstanceOf(User.class, authenticated);
    }

    @Test
    void authenticate_wrongPassword_throwsGenericUnauthorized() {
        String email = uniqueEmail("wrongpw");
        registerTracked("Wrong Pw User", email, "CorrectPass#1", Role.USER);

        UnauthorizedAccessException ex = assertThrows(
                UnauthorizedAccessException.class,
                () -> authService.authenticate(email, "WrongPass#1"));

        assertEquals("Invalid email or password", ex.getMessage());
    }

    @Test
    void authenticate_unknownAccount_throwsSameGenericUnauthorized() {
        String email = uniqueEmail("unknown");

        UnauthorizedAccessException ex = assertThrows(
                UnauthorizedAccessException.class,
                () -> authService.authenticate(email, "AnyPass#1"));

        assertEquals("Invalid email or password", ex.getMessage());
    }

    @Test
    void authenticate_emptyOrNullIdentifier_rejected() {
        assertThrows(IllegalArgumentException.class, () -> authService.authenticate(null, "Pass#123"));
        assertThrows(IllegalArgumentException.class, () -> authService.authenticate("", "Pass#123"));
        assertThrows(IllegalArgumentException.class, () -> authService.authenticate("   ", "Pass#123"));
    }

    @Test
    void authenticate_emptyOrNullPassword_rejected() {
        String email = uniqueEmail("emptypw");
        assertThrows(IllegalArgumentException.class, () -> authService.authenticate(email, null));
        assertThrows(IllegalArgumentException.class, () -> authService.authenticate(email, ""));
        assertThrows(IllegalArgumentException.class, () -> authService.authenticate(email, "   "));
    }

    @Test
    void authenticate_malformedStoredHash_failsSafely() {
        String email = uniqueEmail("malformed");
        User legacyOrCorrupt = new User(0, "Corrupt Hash User", email, "not-a-pbkdf2-hash");
        userDao.save(legacyOrCorrupt);
        createdUserIds.add(legacyOrCorrupt.getId());

        UnauthorizedAccessException ex = assertThrows(
                UnauthorizedAccessException.class,
                () -> authService.authenticate(email, "not-a-pbkdf2-hash"));

        assertEquals("Invalid email or password", ex.getMessage());
    }

    @Test
    void register_publicDefault_assignsUserRole() {
        String email = uniqueEmail("pubuser");
        AppUser created = authService.register("Public User", email, "PublicPass#2026");
        createdUserIds.add(created.getId());

        assertEquals(Role.USER, created.getRole());
        assertInstanceOf(User.class, created);

        AppUser authenticated = authService.authenticate(email, "PublicPass#2026");
        assertEquals(Role.USER, authenticated.getRole());
    }

    @Test
    void register_publicWithPrivilegedRole_rejectedAndDoesNotPersist() {
        String adminEmail = uniqueEmail("escalate_admin");
        String advisorEmail = uniqueEmail("escalate_advisor");

        assertThrows(UnauthorizedAccessException.class,
                () -> authService.register("Attacker Admin", adminEmail, "Pass#2026", Role.ADMIN));
        assertThrows(UnauthorizedAccessException.class,
                () -> authService.register("Attacker Advisor", advisorEmail, "Pass#2026", Role.ADVISOR));

        assertNull(userDao.findByEmail(adminEmail));
        assertNull(userDao.findByEmail(advisorEmail));
    }

    @Test
    void createAccount_nonAdminOrNullActor_rejectedAndDoesNotPersist() {
        AppUser standardUser = registerTracked("Regular", uniqueEmail("actor_user"), "UserPass#2026");
        AppUser advisor = createTrackedAsAdmin("Advisor", uniqueEmail("actor_adv"), "AdvPass#2026", Role.ADVISOR);

        String targetEmail = uniqueEmail("unauth_target");
        assertThrows(UnauthorizedAccessException.class,
                () -> authService.createAccount(null, "Target", targetEmail, "Pass#2026", Role.ADMIN));
        assertThrows(UnauthorizedAccessException.class,
                () -> authService.createAccount(standardUser, "Target", targetEmail, "Pass#2026", Role.ADMIN));
        assertThrows(UnauthorizedAccessException.class,
                () -> authService.createAccount(advisor, "Target", targetEmail, "Pass#2026", Role.ADVISOR));

        assertNull(userDao.findByEmail(targetEmail));
    }

    @Test
    void authenticate_maliciousIterationCountInStoredHash_failsSafely() {
        String lowIterEmail = uniqueEmail("lowiter");
        String highIterEmail = uniqueEmail("highiter");
        User lowIterUser = new User(0, "Low Iter", lowIterEmail,
                "pbkdf2_sha256:v1:1:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        User highIterUser = new User(0, "High Iter", highIterEmail,
                "pbkdf2_sha256:v1:9999999:AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        userDao.save(lowIterUser);
        userDao.save(highIterUser);
        createdUserIds.add(lowIterUser.getId());
        createdUserIds.add(highIterUser.getId());

        UnauthorizedAccessException lowEx = assertThrows(UnauthorizedAccessException.class,
                () -> authService.authenticate(lowIterEmail, "AnyPass#2026"));
        UnauthorizedAccessException highEx = assertThrows(UnauthorizedAccessException.class,
                () -> authService.authenticate(highIterEmail, "AnyPass#2026"));

        assertEquals("Invalid email or password", lowEx.getMessage());
        assertEquals("Invalid email or password", highEx.getMessage());
    }

    @Test
    void authenticate_adminAccount_returnsAdminRoleAndType() {
        String email = uniqueEmail("admin");
        createTrackedAsAdmin("Platform Admin", email, "AdminPass#2026", Role.ADMIN);

        AppUser authenticated = authService.authenticate(email, "AdminPass#2026");

        assertEquals(Role.ADMIN, authenticated.getRole());
        assertInstanceOf(Admin.class, authenticated);
        assertDoesNotThrow(() -> AccessControl.require(authenticated, "MANAGE_USERS"));
    }

    @Test
    void authenticate_userAccount_returnsUserRoleAndType() {
        String email = uniqueEmail("user");
        registerTracked("Standard User", email, "UserPass#2026", Role.USER);

        AppUser authenticated = authService.authenticate(email, "UserPass#2026");

        assertEquals(Role.USER, authenticated.getRole());
        assertInstanceOf(User.class, authenticated);
        assertDoesNotThrow(() -> AccessControl.require(authenticated, "TRACK_EXPENSES"));
    }

    @Test
    void authenticate_advisorAccount_returnsAdvisorRoleAndType() {
        String email = uniqueEmail("advisor");
        createTrackedAsAdmin("Finance Advisor", email, "AdvisorPass#2026", Role.ADVISOR);

        AppUser authenticated = authService.authenticate(email, "AdvisorPass#2026");

        assertEquals(Role.ADVISOR, authenticated.getRole());
        assertInstanceOf(FinancialAdvisor.class, authenticated);
        assertDoesNotThrow(() -> AccessControl.require(authenticated, "GIVE_ADVICE"));
    }

    private AppUser registerTracked(String name, String email, String rawPassword) {
        AppUser created = authService.register(name, email, rawPassword);
        createdUserIds.add(created.getId());
        return created;
    }

    private AppUser registerTracked(String name, String email, String rawPassword, Role role) {
        AppUser created = authService.register(name, email, rawPassword, role);
        createdUserIds.add(created.getId());
        return created;
    }

    private AppUser createTrackedAsAdmin(String name, String email, String rawPassword, Role role) {
        Admin adminActor = new Admin(0, "Test Admin Actor", "actor@pfm-test.local", "unused");
        AppUser created = authService.createAccount(adminActor, name, email, rawPassword, role);
        createdUserIds.add(created.getId());
        return created;
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "_" + System.nanoTime() + "@pfm-test.local";
    }
}
