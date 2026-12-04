package com.pfm.service;

import com.pfm.dao.FeedbackDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Feedback;
import com.pfm.model.Role;
import com.pfm.util.DBConnectionUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Authorization, status validation, and persistence coordination for user feedback.
 */
public class FeedbackService {

    private static final String PERMISSION_VIEW_FEEDBACK = "VIEW_FEEDBACK";

    private final FeedbackDao feedbackDao;
    private final UserDao userDao;

    public FeedbackService() {
        this(new FeedbackDao(), new UserDao());
    }

    public FeedbackService(FeedbackDao feedbackDao, UserDao userDao) {
        this.feedbackDao = Objects.requireNonNull(feedbackDao, "feedbackDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
    }

    /**
     * Submits new feedback from an authenticated {@link Role#USER} with initial status {@code OPEN}.
     */
    public Feedback submitFeedback(AppUser actor, String message) {
        int userId = AccessControl.requireActor(actor, Role.USER, null);
        String normalizedMessage = Feedback.requireValidMessage(message);

        return executeInTransaction("submit feedback for user " + userId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);

            Feedback feedback = new Feedback(0, userId, normalizedMessage);
            feedbackDao.save(conn, feedback);
            if (feedback.getId() <= 0) {
                throw new DataAccessException("Feedback insert did not yield a generated ID", null);
            }
            Feedback persisted = feedbackDao.findByIdAndUserId(conn, feedback.getId(), userId);
            if (persisted == null) {
                throw new DataAccessException(
                        "Persisted feedback " + feedback.getId() + " could not be reloaded", null);
            }
            return persisted;
        });
    }

    /**
     * Retrieves all feedback submitted by the authenticated {@link Role#USER}.
     */
    public List<Feedback> getUserFeedback(AppUser actor) {
        int userId = AccessControl.requireActor(actor, Role.USER, null);
        return executeInTransaction("list feedback for user " + userId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            return feedbackDao.findByUserId(conn, userId);
        });
    }

    /**
     * Retrieves a single feedback record: Users can access only their own records,
     * while Admins holding {@code VIEW_FEEDBACK} can inspect any feedback ticket.
     */
    public Feedback getFeedbackById(AppUser actor, int feedbackId) {
        if (actor == null) {
            throw new UnauthorizedAccessException("Authenticated user is required");
        }
        if (feedbackId <= 0) {
            throw new IllegalArgumentException("Feedback ID must be positive");
        }
        if (actor.getRole() == Role.ADMIN) {
            int adminId = AccessControl.requireActor(actor, Role.ADMIN, PERMISSION_VIEW_FEEDBACK);
            return executeInTransaction("admin get feedback " + feedbackId, conn -> {
                AccessControl.verifyPersistedActor(userDao, conn, adminId, Role.ADMIN);
                Feedback feedback = feedbackDao.findById(conn, feedbackId);
                if (feedback == null) {
                    throw new IllegalArgumentException("Feedback " + feedbackId + " does not exist");
                }
                return feedback;
            });
        }
        if (actor.getRole() == Role.USER) {
            int userId = AccessControl.requireActor(actor, Role.USER, null);
            return executeInTransaction("user get feedback " + feedbackId, conn -> {
                AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
                Feedback feedback = feedbackDao.findByIdAndUserId(conn, feedbackId, userId);
                if (feedback == null) {
                    throw new UnauthorizedAccessException(
                            "Feedback " + feedbackId + " is not accessible for user " + userId);
                }
                return feedback;
            });
        }
        throw new UnauthorizedAccessException(
                "Role " + actor.getRole() + " is not permitted to access feedback");
    }

    /**
     * Retrieves all feedback tickets for administrative review ({@code VIEW_FEEDBACK}).
     */
    public List<Feedback> getAllFeedback(AppUser actor) {
        int adminId = AccessControl.requireActor(actor, Role.ADMIN, PERMISSION_VIEW_FEEDBACK);
        return executeInTransaction("admin list all feedback", conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, adminId, Role.ADMIN);
            return feedbackDao.findAll(conn);
        });
    }

    /**
     * Retrieves feedback tickets filtered by validated status for administrative review ({@code VIEW_FEEDBACK}).
     */
    public List<Feedback> getFeedbackByStatus(AppUser actor, String status) {
        int adminId = AccessControl.requireActor(actor, Role.ADMIN, PERMISSION_VIEW_FEEDBACK);
        String normalizedStatus = Feedback.requireValidStatus(status);
        return executeInTransaction("admin list feedback by status " + normalizedStatus, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, adminId, Role.ADMIN);
            return feedbackDao.findByStatus(conn, normalizedStatus);
        });
    }

    /**
     * Updates the status of an existing feedback ticket; restricted to {@link Role#ADMIN}
     * holding {@code VIEW_FEEDBACK}.
     */
    public Feedback updateFeedbackStatus(AppUser actor, int feedbackId, String newStatus) {
        int adminId = AccessControl.requireActor(actor, Role.ADMIN, PERMISSION_VIEW_FEEDBACK);
        if (feedbackId <= 0) {
            throw new IllegalArgumentException("Feedback ID must be positive");
        }
        String normalizedStatus = Feedback.requireValidStatus(newStatus);

        return executeInTransaction("update feedback status " + feedbackId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, adminId, Role.ADMIN);
            Feedback existing = feedbackDao.findById(conn, feedbackId);
            if (existing == null) {
                throw new IllegalArgumentException("Feedback " + feedbackId + " does not exist");
            }
            int rows = feedbackDao.updateStatus(conn, feedbackId, normalizedStatus);
            if (rows != 1) {
                throw new DataAccessException(
                        "Feedback " + feedbackId + " status was not updated (rows affected: " + rows + ")",
                        null);
            }
            return feedbackDao.findById(conn, feedbackId);
        });
    }

    @FunctionalInterface
    private interface TransactionWork<T> {
        T execute(Connection conn) throws SQLException;
    }

    private <T> T executeInTransaction(String targetLabel, TransactionWork<T> work) {
        boolean committed = false;
        T result = null;
        try (Connection conn = DBConnectionUtil.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            boolean commitAttempted = false;
            boolean rolledBack = false;
            Throwable primaryError = null;
            try {
                if (originalAutoCommit) {
                    conn.setAutoCommit(false);
                }

                result = work.execute(conn);

                commitAttempted = true;
                conn.commit();
                committed = true;
            } catch (SQLException | RuntimeException e) {
                primaryError = e;
                if (!committed) {
                    try {
                        conn.rollback();
                        rolledBack = true;
                    } catch (SQLException rollbackEx) {
                        e.addSuppressed(rollbackEx);
                    }
                }
                if (commitAttempted && !committed) {
                    DataAccessException uncertainEx = new DataAccessException(
                            "Transaction commit failed; transaction outcome is uncertain", e);
                    primaryError = uncertainEx;
                    throw uncertainEx;
                }
                throw e;
            } finally {
                boolean safeToRestoreAutoCommit = committed || (!commitAttempted && rolledBack);
                if (safeToRestoreAutoCommit && originalAutoCommit) {
                    try {
                        conn.setAutoCommit(true);
                    } catch (SQLException autoCommitEx) {
                        if (primaryError != null) {
                            primaryError.addSuppressed(autoCommitEx);
                        } else if (committed) {
                            System.err.println("Post-commit auto-commit restoration warning for "
                                    + targetLabel + ": " + autoCommitEx.getMessage());
                        } else {
                            throw autoCommitEx;
                        }
                    }
                }
            }
        } catch (SQLException e) {
            if (!committed) {
                throw new DataAccessException("Transaction failed", e);
            }
            System.err.println("Post-commit connection cleanup warning for "
                    + targetLabel + ": " + e.getMessage());
        }
        return result;
    }
}
