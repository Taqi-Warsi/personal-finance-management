package com.pfm.service;

import com.pfm.dao.FeedbackDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.Feedback;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Role;
import com.pfm.model.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FeedbackServiceTest {

    private final FeedbackDao feedbackDao = new FeedbackDao();
    private final UserDao userDao = new UserDao();
    private final FeedbackService feedbackService = new FeedbackService(feedbackDao, userDao);

    private final User validUser =
            new User(1, "User", "user@pfm-test.local", "hash");
    private final FinancialAdvisor validAdvisor =
            new FinancialAdvisor(2, "Advisor", "adv@pfm-test.local", "hash");
    private final Admin validAdmin =
            new Admin(3, "Admin", "admin@pfm-test.local", "hash");

    @Test
    void submitAndRetrieveFeedback_unauthorizedRoles_rejected() {
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.submitFeedback(null, "Please add export"));
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.submitFeedback(validAdvisor, "Please add export"));
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.submitFeedback(validAdmin, "Please add export"));

        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getUserFeedback(null));
        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getUserFeedback(validAdvisor));
        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getUserFeedback(validAdmin));

        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getFeedbackById(null, 1));
        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getFeedbackById(validAdvisor, 1));
    }

    @Test
    void adminReviewAndStatusUpdate_unauthorizedRolesOrMissingPermission_rejected() {
        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getAllFeedback(null));
        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getAllFeedback(validUser));
        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getAllFeedback(validAdvisor));

        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getFeedbackByStatus(null, "OPEN"));
        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getFeedbackByStatus(validUser, "OPEN"));
        assertThrows(UnauthorizedAccessException.class, () -> feedbackService.getFeedbackByStatus(validAdvisor, "OPEN"));

        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.updateFeedbackStatus(null, 1, "RESOLVED"));
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.updateFeedbackStatus(validUser, 1, "RESOLVED"));
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.updateFeedbackStatus(validAdvisor, 1, "RESOLVED"));

        AppUser adminWithoutViewFeedback = new AppUser(3, "Limited Admin", "la@pfm.local", "h", Role.ADMIN) {
            @Override public String getDashboardSummary() { return ""; }
            @Override public List<String> getPermissions() { return List.of("MANAGE_USERS"); }
        };
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.getAllFeedback(adminWithoutViewFeedback));
        assertThrows(UnauthorizedAccessException.class,
                () -> feedbackService.updateFeedbackStatus(adminWithoutViewFeedback, 1, "RESOLVED"));
    }

    @Test
    void invalidIdsMessagesAndStatuses_rejected() {
        User invalidUser = new User(0, "Invalid", "inv@pfm.local", "hash");
        Admin invalidAdmin = new Admin(-2, "InvalidAdmin", "inva@pfm.local", "hash");

        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.submitFeedback(invalidUser, "Valid message"));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.submitFeedback(validUser, null));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.submitFeedback(validUser, "   "));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.submitFeedback(validUser, "f".repeat(Feedback.MAX_MESSAGE_LENGTH + 1)));

        assertThrows(IllegalArgumentException.class, () -> feedbackService.getUserFeedback(invalidUser));
        assertThrows(IllegalArgumentException.class, () -> feedbackService.getFeedbackById(validUser, 0));

        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.getFeedbackByStatus(validAdmin, null));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.getFeedbackByStatus(validAdmin, "  "));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.getFeedbackByStatus(validAdmin, "CLOSED"));

        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateFeedbackStatus(invalidAdmin, 1, "RESOLVED"));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateFeedbackStatus(validAdmin, 0, "RESOLVED"));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateFeedbackStatus(validAdmin, 1, null));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateFeedbackStatus(validAdmin, 1, ""));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateFeedbackStatus(validAdmin, 1, "   "));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateFeedbackStatus(validAdmin, 1, "PENDING"));
        assertThrows(IllegalArgumentException.class,
                () -> feedbackService.updateFeedbackStatus(validAdmin, 1, "CLOSED"));
    }

    @Test
    void feedbackModelAndDao_validationAndNullGuards_enforced() {
        assertThrows(IllegalArgumentException.class, () -> new Feedback(0, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new Feedback(0, 1, " "));
        assertThrows(IllegalArgumentException.class,
                () -> new Feedback(0, 1, "x".repeat(Feedback.MAX_MESSAGE_LENGTH + 1)));

        Feedback fb = new Feedback(0, 1, "  Add dark mode  ");
        assertEquals("Add dark mode", fb.getMessage());
        assertEquals("OPEN", fb.getStatus());

        fb.setStatus("IN_PROGRESS");
        assertEquals("IN_PROGRESS", fb.getStatus());
        fb.setStatus("RESOLVED");
        assertEquals("RESOLVED", fb.getStatus());
        assertThrows(IllegalArgumentException.class, () -> fb.setStatus(null));
        assertThrows(IllegalArgumentException.class, () -> fb.setStatus("  "));
        assertThrows(IllegalArgumentException.class, () -> fb.setStatus("DONE"));

        Connection stubConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> null);

        assertThrows(IllegalArgumentException.class, () -> feedbackDao.save(null));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.save(null, fb));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.save(stubConn, null));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.findById(null, 1));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.findByIdAndUserId(null, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.findByUserId(null, 1));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.findByStatus(null, "OPEN"));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.findByStatus(stubConn, " "));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.findAll(null));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.updateStatus(null, 1, "RESOLVED"));
        assertThrows(IllegalArgumentException.class, () -> feedbackDao.updateStatus(stubConn, 1, "INVALID"));
    }
}
