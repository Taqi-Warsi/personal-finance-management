package com.pfm.service;

import com.pfm.dao.AdviceDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Advice;
import com.pfm.model.AppUser;
import com.pfm.model.Role;
import com.pfm.util.DBConnectionUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Authorization, role verification, and persistence coordination for financial advice.
 */
public class AdviceService {

    private static final String PERMISSION_GIVE_ADVICE = "GIVE_ADVICE";
    private static final String PERMISSION_VIEW_ADVICE_HISTORY = "VIEW_ADVICE_HISTORY";
    private static final String PERMISSION_VIEW_ADVICE = "VIEW_ADVICE";

    private final AdviceDao adviceDao;
    private final UserDao userDao;

    public AdviceService() {
        this(new AdviceDao(), new UserDao());
    }

    public AdviceService(AdviceDao adviceDao, UserDao userDao) {
        this.adviceDao = Objects.requireNonNull(adviceDao, "adviceDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
    }

    /**
     * Creates new financial advice authored by an authenticated {@link Role#ADVISOR}
     * targeting a persisted {@link Role#USER} account.
     */
    public Advice createAdvice(AppUser actor, int targetUserId, String message) {
        int advisorId = AccessControl.requireActor(actor, Role.ADVISOR, PERMISSION_GIVE_ADVICE);
        if (targetUserId <= 0) {
            throw new IllegalArgumentException("Target user ID must be positive");
        }
        String normalizedMessage = Advice.requireValidMessage(message);

        return executeInTransaction("create advice for user " + targetUserId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, advisorId, Role.ADVISOR);
            AccessControl.verifyPersistedTarget(userDao, conn, targetUserId, Role.USER, "Target user");

            Advice advice = new Advice(0, advisorId, targetUserId, normalizedMessage);
            adviceDao.save(conn, advice);
            if (advice.getId() <= 0) {
                throw new DataAccessException("Advice insert did not yield a generated ID", null);
            }
            Advice persisted = adviceDao.findByIdAndAdvisorId(conn, advice.getId(), advisorId);
            if (persisted == null) {
                throw new DataAccessException(
                        "Persisted advice " + advice.getId() + " could not be reloaded", null);
            }
            return persisted;
        });
    }

    /**
     * Lists advice addressed to the authenticated {@link Role#USER}.
     */
    public List<Advice> getAdviceForUser(AppUser actor) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_VIEW_ADVICE);
        return executeInTransaction("list advice for user " + userId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            return adviceDao.findByUserId(conn, userId);
        });
    }

    /**
     * Retrieves a single advice entry owned by the authenticated {@link Role#USER}.
     */
    public Advice getAdviceByIdForUser(AppUser actor, int adviceId) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_VIEW_ADVICE);
        if (adviceId <= 0) {
            throw new IllegalArgumentException("Advice ID must be positive");
        }
        return executeInTransaction("get advice " + adviceId + " for user " + userId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            Advice advice = adviceDao.findByIdAndUserId(conn, adviceId, userId);
            if (advice == null) {
                throw new UnauthorizedAccessException(
                        "Advice " + adviceId + " is not accessible for user " + userId);
            }
            return advice;
        });
    }

    /**
     * Lists advice authored by the authenticated {@link Role#ADVISOR}.
     */
    public List<Advice> getAdviceByAdvisor(AppUser actor) {
        int advisorId = AccessControl.requireActor(actor, Role.ADVISOR, PERMISSION_VIEW_ADVICE_HISTORY);
        return executeInTransaction("list advice for advisor " + advisorId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, advisorId, Role.ADVISOR);
            return adviceDao.findByAdvisorId(conn, advisorId);
        });
    }

    /**
     * Updates the message of advice authored by the authenticated {@link Role#ADVISOR}.
     */
    public Advice updateAdvice(AppUser actor, int adviceId, String newMessage) {
        int advisorId = AccessControl.requireActor(actor, Role.ADVISOR, PERMISSION_GIVE_ADVICE);
        if (adviceId <= 0) {
            throw new IllegalArgumentException("Advice ID must be positive");
        }
        String normalizedMessage = Advice.requireValidMessage(newMessage);

        return executeInTransaction("update advice " + adviceId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, advisorId, Role.ADVISOR);
            Advice existing = adviceDao.findByIdAndAdvisorId(conn, adviceId, advisorId);
            if (existing == null) {
                throw new UnauthorizedAccessException(
                        "Advice " + adviceId + " is not accessible for advisor " + advisorId);
            }
            int rows = adviceDao.updateByIdAndAdvisorId(conn, adviceId, advisorId, normalizedMessage);
            if (rows != 1) {
                throw new DataAccessException(
                        "Advice " + adviceId + " was not updated (rows affected: " + rows + ")", null);
            }
            return adviceDao.findByIdAndAdvisorId(conn, adviceId, advisorId);
        });
    }

    /**
     * Deletes advice authored by the authenticated {@link Role#ADVISOR}.
     */
    public void deleteAdvice(AppUser actor, int adviceId) {
        int advisorId = AccessControl.requireActor(actor, Role.ADVISOR, PERMISSION_GIVE_ADVICE);
        if (adviceId <= 0) {
            throw new IllegalArgumentException("Advice ID must be positive");
        }

        executeInTransaction("delete advice " + adviceId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, advisorId, Role.ADVISOR);
            int rows = adviceDao.deleteByIdAndAdvisorId(conn, adviceId, advisorId);
            if (rows == 0) {
                throw new UnauthorizedAccessException(
                        "Advice " + adviceId + " is not accessible for advisor " + advisorId);
            }
            if (rows != 1) {
                throw new DataAccessException(
                        "Advice " + adviceId + " delete affected unexpected rows: " + rows, null);
            }
            return null;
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
