package com.pfm.service;

import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccessControlTest {

    @Test
    void require_nullUser_throwsUnauthorizedAccessException() {
        UnauthorizedAccessException ex = assertThrows(
                UnauthorizedAccessException.class,
                () -> AccessControl.require(null, "TRACK_EXPENSES"));

        assertEquals("Authenticated user is required", ex.getMessage());
    }

    @Test
    void require_nullOrBlankPermission_throwsIllegalArgumentException() {
        User user = new User(1, "Standard User", "user@pfm.com", "hash");

        assertThrows(IllegalArgumentException.class, () -> AccessControl.require(user, null));
        assertThrows(IllegalArgumentException.class, () -> AccessControl.require(user, ""));
        assertThrows(IllegalArgumentException.class, () -> AccessControl.require(user, "   "));
    }

    @Test
    void require_validUserWithPermission_succeeds() {
        User user = new User(1, "Standard User", "user@pfm.com", "hash");

        assertDoesNotThrow(() -> AccessControl.require(user, "TRACK_EXPENSES"));
        assertDoesNotThrow(() -> AccessControl.require(user, "MANAGE_GOALS"));
    }

    @Test
    void require_userWithoutPermission_throwsUnauthorizedAccessException() {
        User user = new User(1, "Standard User", "user@pfm.com", "hash");

        assertThrows(UnauthorizedAccessException.class,
                () -> AccessControl.require(user, "MANAGE_USERS"));
    }

    @Test
    void require_adminAndAdvisorPermissions_preserved() {
        Admin admin = new Admin(1, "Platform Admin", "admin@pfm.com", "hash");
        FinancialAdvisor advisor = new FinancialAdvisor(2, "Advisor", "advisor@pfm.com", "hash");

        assertDoesNotThrow(() -> AccessControl.require(admin, "MANAGE_USERS"));
        assertThrows(UnauthorizedAccessException.class,
                () -> AccessControl.require(admin, "TRACK_EXPENSES"));
        assertThrows(UnauthorizedAccessException.class,
                () -> AccessControl.require(admin, "MANAGE_GOALS"));

        assertDoesNotThrow(() -> AccessControl.require(advisor, "GIVE_ADVICE"));
        assertThrows(UnauthorizedAccessException.class,
                () -> AccessControl.require(advisor, "MANAGE_USERS"));
        assertThrows(UnauthorizedAccessException.class,
                () -> AccessControl.require(advisor, "MANAGE_GOALS"));
    }
}
