package com.pfm.service;

import com.pfm.dao.AdviceDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.Advice;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.User;
import com.pfm.util.DBConnectionUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdviceServiceIntegrationTest {

    private final UserDao userDao = new UserDao();
    private final AdviceDao adviceDao = new AdviceDao();
    private final AdviceService adviceService = new AdviceService(adviceDao, userDao);
    private final List<Integer> createdUserIds = new ArrayList<>();

    private FinancialAdvisor advisor1;
    private FinancialAdvisor advisor2;
    private User user1;
    private User user2;
    private Admin admin;

    @BeforeAll
    static void verifyTestDatabase() throws SQLException {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            assertEquals("pfm_test_db", conn.getCatalog(),
                    "Tests must execute against pfm_test_db only");
        }
    }

    @BeforeEach
    void setUpAccounts() {
        long suffix = System.nanoTime();
        advisor1 = new FinancialAdvisor(0, "Advisor 1", "a1_" + suffix + "@pfm-test.local", "hash");
        advisor2 = new FinancialAdvisor(0, "Advisor 2", "a2_" + suffix + "@pfm-test.local", "hash");
        user1 = new User(0, "User 1", "u1_" + suffix + "@pfm-test.local", "hash");
        user2 = new User(0, "User 2", "u2_" + suffix + "@pfm-test.local", "hash");
        admin = new Admin(0, "Admin", "adm_" + suffix + "@pfm-test.local", "hash");

        userDao.save(advisor1);
        userDao.save(advisor2);
        userDao.save(user1);
        userDao.save(user2);
        userDao.save(admin);

        createdUserIds.add(advisor1.getId());
        createdUserIds.add(advisor2.getId());
        createdUserIds.add(user1.getId());
        createdUserIds.add(user2.getId());
        createdUserIds.add(admin.getId());
    }

    @AfterEach
    void cleanUp() {
        for (Integer uid : createdUserIds) {
            userDao.delete(uid);
        }
        createdUserIds.clear();
    }

    @Test
    void createRetrieveUpdateAndDeleteAdvice_ownershipAndRoleIsolation() {
        Advice first = adviceService.createAdvice(advisor1, user1.getId(), "  Increase emergency fund  ");
        Advice second = adviceService.createAdvice(advisor1, user2.getId(), "Reduce dining budget");
        Advice otherAdvisorAdvice = adviceService.createAdvice(advisor2, user1.getId(), "Track travel expenses");

        assertTrue(first.getId() > 0);
        assertEquals(advisor1.getId(), first.getAdvisorId());
        assertEquals(user1.getId(), first.getUserId());
        assertEquals("Increase emergency fund", first.getMessage());
        assertNotNull(first.getCreatedAt());

        // User sees only their own advice (both advisor1 and advisor2 entries addressed to user1)
        List<Advice> user1Advice = adviceService.getAdviceForUser(user1);
        assertEquals(2, user1Advice.size());
        assertEquals(otherAdvisorAdvice.getId(), user1Advice.get(0).getId());
        assertEquals(first.getId(), user1Advice.get(1).getId());
        assertTrue(user1Advice.stream().noneMatch(a -> a.getId() == second.getId()));

        // Single advice lookup scoped by user ownership
        assertEquals("Increase emergency fund",
                adviceService.getAdviceByIdForUser(user1, first.getId()).getMessage());
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.getAdviceByIdForUser(user2, first.getId()));

        // Advisor sees only advice they personally created
        List<Advice> advisor1History = adviceService.getAdviceByAdvisor(advisor1);
        assertEquals(2, advisor1History.size());
        assertTrue(advisor1History.stream().noneMatch(a -> a.getId() == otherAdvisorAdvice.getId()));

        // Cross-advisor update/delete rejected
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.updateAdvice(advisor2, first.getId(), "Tampered"));
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.deleteAdvice(advisor2, first.getId()));

        // Owner advisor update preserves createdAt and updates message
        Advice updated = adviceService.updateAdvice(advisor1, first.getId(), "Build 6-month emergency fund");
        assertEquals("Build 6-month emergency fund", updated.getMessage());
        assertEquals(first.getCreatedAt(), updated.getCreatedAt());

        // Owner advisor delete succeeds and prevents repeat delete
        adviceService.deleteAdvice(advisor1, first.getId());
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.getAdviceByIdForUser(user1, first.getId()));
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.deleteAdvice(advisor1, first.getId()));
    }

    @Test
    void createAdvice_invalidTargetsAndImpersonation_rejected() {
        // Non-existent target user
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.createAdvice(advisor1, 999_999_999, "Hello"));

        // Target is an Admin or another Advisor, not Role.USER
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.createAdvice(advisor1, admin.getId(), "Hello Admin"));
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.createAdvice(advisor1, advisor2.getId(), "Hello Advisor"));

        // Impersonation: standard User ID wrapped in FinancialAdvisor object must be rejected
        FinancialAdvisor forgedAdvisor = new FinancialAdvisor(
                user1.getId(), user1.getName(), user1.getEmail(), "hash");
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.createAdvice(forgedAdvisor, user2.getId(), "Forged advice"));
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.getAdviceByAdvisor(forgedAdvisor));
    }
}
