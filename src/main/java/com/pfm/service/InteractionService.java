package com.pfm.service;

import com.pfm.dao.InteractionDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Interaction;
import com.pfm.model.Role;
import com.pfm.util.DBConnectionUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Authorization, participant validation, and chronological history retrieval for
 * advisor-user interactions.
 *
 * <p>Message creation is restricted to {@link Role#ADVISOR} holding {@code MESSAGE_USERS}
 * because standard {@link Role#USER} permissions do not authorize user-initiated messaging.
 */
public class InteractionService {

    private static final String PERMISSION_MESSAGE_USERS = "MESSAGE_USERS";

    private final InteractionDao interactionDao;
    private final UserDao userDao;

    public InteractionService() {
        this(new InteractionDao(), new UserDao());
    }

    public InteractionService(InteractionDao interactionDao, UserDao userDao) {
        this.interactionDao = Objects.requireNonNull(interactionDao, "interactionDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
    }

    /**
     * Records an advisor-initiated interaction targeting a persisted {@link Role#USER} account.
     */
    public Interaction sendMessage(AppUser actor, int targetUserId, String message) {
        int advisorId = AccessControl.requireActor(actor, Role.ADVISOR, PERMISSION_MESSAGE_USERS);
        if (targetUserId <= 0) {
            throw new IllegalArgumentException("Target user ID must be positive");
        }
        String normalizedMessage = Interaction.requireValidMessage(message);

        return executeInTransaction("send interaction to user " + targetUserId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, advisorId, Role.ADVISOR);
            AccessControl.verifyPersistedTarget(userDao, conn, targetUserId, Role.USER, "Target user");

            Interaction interaction = new Interaction(0, advisorId, targetUserId, normalizedMessage);
            interactionDao.save(conn, interaction);
            if (interaction.getId() <= 0) {
                throw new DataAccessException("Interaction insert did not yield a generated ID", null);
            }
            Interaction persisted = interactionDao.findByIdAndAdvisorId(conn, interaction.getId(), advisorId);
            if (persisted == null) {
                throw new DataAccessException(
                        "Persisted interaction " + interaction.getId() + " could not be reloaded", null);
            }
            return persisted;
        });
    }

    /**
     * Lists chronological interactions involving the authenticated {@link Role#ADVISOR}.
     */
    public List<Interaction> getAdvisorInteractions(AppUser actor) {
        int advisorId = AccessControl.requireActor(actor, Role.ADVISOR, PERMISSION_MESSAGE_USERS);
        return executeInTransaction("list interactions for advisor " + advisorId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, advisorId, Role.ADVISOR);
            return interactionDao.findByAdvisorId(conn, advisorId);
        });
    }

    /**
     * Lists chronological interactions involving the authenticated {@link Role#USER}.
     */
    public List<Interaction> getUserInteractions(AppUser actor) {
        int userId = AccessControl.requireActor(actor, Role.USER, null);
        return executeInTransaction("list interactions for user " + userId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            return interactionDao.findByUserId(conn, userId);
        });
    }

    /**
     * Lists chronological conversation history between the authenticated actor
     * ({@link Role#ADVISOR} or {@link Role#USER}) and the specified counterpart participant.
     */
    public List<Interaction> getConversation(AppUser actor, int otherParticipantId) {
        if (actor == null) {
            throw new UnauthorizedAccessException("Authenticated user is required");
        }
        if (otherParticipantId <= 0) {
            throw new IllegalArgumentException("Participant ID must be positive");
        }
        if (actor.getRole() == Role.ADVISOR) {
            int advisorId = AccessControl.requireActor(actor, Role.ADVISOR, PERMISSION_MESSAGE_USERS);
            return executeInTransaction("advisor conversation " + advisorId + "-" + otherParticipantId, conn -> {
                AccessControl.verifyPersistedActor(userDao, conn, advisorId, Role.ADVISOR);
                AccessControl.verifyPersistedTarget(userDao, conn, otherParticipantId, Role.USER, "Target user");
                return interactionDao.findByAdvisorAndUser(conn, advisorId, otherParticipantId);
            });
        }
        if (actor.getRole() == Role.USER) {
            int userId = AccessControl.requireActor(actor, Role.USER, null);
            return executeInTransaction("user conversation " + otherParticipantId + "-" + userId, conn -> {
                AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
                AccessControl.verifyPersistedTarget(
                        userDao, conn, otherParticipantId, Role.ADVISOR, "Target advisor");
                return interactionDao.findByAdvisorAndUser(conn, otherParticipantId, userId);
            });
        }
        throw new UnauthorizedAccessException(
                "Role " + actor.getRole() + " is not permitted to access advisor-user conversations");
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
