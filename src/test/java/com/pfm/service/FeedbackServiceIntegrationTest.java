package com.pfm.service;

import com.pfm.dao.FeedbackDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.Feedback;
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

class FeedbackServiceIntegrationTest {

    private final UserDao userDao = new UserDao();
    private final FeedbackDao feedbackDao = new FeedbackDao();
    private final FeedbackService feedbackService = new FeedbackService(feedbackDao, userDao);
    private final List<Integer> createdUserIds = new ArrayList<>();

    private User user1;
    private User user2;
    private FinancialAdvisor advisor;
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
        user1 = new User(0, "FB User 1", "fbu1_" + suffix + "@pfm-test.local", "hash");
        user2 = new User(0, "FB User 2", "fbu2_" + suffix + "@pfm-test.local", "hash");
        advisor = new FinancialAdvisor(0, "FB Advisor", "fbadv_" + suffix + "@pfm-test.local", "hash");
        admin = new Admin(0, "FB Admin", "fbadm_" + suffix + "@pfm-test.local", "hash");

        userDao.save(user1);
        userDao.save(user2);
        userDao.save(advisor);
        userDao.save(admin);

        createdUserIds.add(user1.getId());
        createdUserIds.add(user2.getId());
        createdUserIds.add(advisor.getId());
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
    void submitRetrieveAndAdminStatusWorkflow_ownershipAndAllowedStatusesEnforced() {
        Feedback fb1 = feedbackService.submitFeedback(user1, "  Add CSV export for reports  ");
        Feedback fb2 = feedbackService.submitFeedback(user1, "Show monthly goal breakdown");
        Feedback fbOther = feedbackService.submitFeedback(user2, "Dark mode request");

        assertTrue(fb1.getId() > 0);
        assertEquals(user1.getId(), fb1.getUserId());
        assertEquals("Add CSV export for reports", fb1.getMessage());
        assertEquals("OPEN", fb1.getStatus());
        assertNotNull(fb1.getCreatedAt());

        // User1 sees only user1 feedback in deterministic order (created_at DESC, id DESC)
        List<Feedback> user1List = feedbackService.getUserFeedback(user1);
        assertEquals(2, user1List.size());
        assertEquals(fb2.getId(), user1List.get(0).getId());
        assertEquals(fb1.getId(), user1List.get(1).getId());
        assertTrue(user1List.stream().noneMatch(f -> f.getId() == fbOther.getId()));

        // User IDOR protection on getFeedbackById
        assertEquals("Add CSV export for reports",
                feedbackService.getFeedbackById(user1, fb1.getId()).getMessage());
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.getFeedbackById(user2, fb1.getId()));

        // User cannot update feedback status
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.updateFeedbackStatus(user1, fb1.getId(), "RESOLVED"));

        // Admin reviews feedback and updates status through approved workflow states
        List<Feedback> all = feedbackService.getAllFeedback(admin);
        assertTrue(all.stream().anyMatch(f -> f.getId() == fb1.getId()));
        assertTrue(all.stream().anyMatch(f -> f.getId() == fbOther.getId()));

        Feedback inProgress = feedbackService.updateFeedbackStatus(admin, fb1.getId(), "IN_PROGRESS");
        assertEquals("IN_PROGRESS", inProgress.getStatus());
        Feedback resolved = feedbackService.updateFeedbackStatus(admin, fb1.getId(), "RESOLVED");
        assertEquals("RESOLVED", resolved.getStatus());
        Feedback reopened = feedbackService.updateFeedbackStatus(admin, fb1.getId(), "OPEN");
        assertEquals("OPEN", reopened.getStatus());

        // Admin filter by status reflects updated state
        feedbackService.updateFeedbackStatus(admin, fb2.getId(), "RESOLVED");
        List<Feedback> resolvedList = feedbackService.getFeedbackByStatus(admin, "RESOLVED");
        assertTrue(resolvedList.stream().anyMatch(f -> f.getId() == fb2.getId()));
        assertTrue(resolvedList.stream().noneMatch(f -> f.getId() == fb1.getId()));

        // Unsupported status and missing ticket rejected
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateFeedbackStatus(admin, fb1.getId(), "CLOSED"));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateFeedbackStatus(admin, 999_999_999, "RESOLVED"));
    }

    @Test
    void submitAndReviewFeedback_invalidAccountsAndImpersonation_rejected() {
        // Non-existent user account
        User missingUser = new User(999_999_999, "Ghost", "ghost@pfm-test.local", "hash");
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.submitFeedback(missingUser, "Ghost feedback"));

        // Admin or Advisor impersonating User
        User forgedUserFromAdmin = new User(admin.getId(), admin.getName(), admin.getEmail(), "hash");
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.submitFeedback(forgedUserFromAdmin, "Spoofed"));

        // User impersonating Admin
        Admin forgedAdminFromUser = new Admin(user1.getId(), user1.getName(), user1.getEmail(), "hash");
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.getAllFeedback(forgedAdminFromUser));
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.updateFeedbackStatus(forgedAdminFromUser, 1, "RESOLVED"));
    }
}
