package com.pfm.service;

import com.pfm.dao.GoalDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Goal;
import com.pfm.model.GoalStatus;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Business logic and transaction boundaries for financial goals and savings tracking.
 */
public class GoalService {

    private static final String PERMISSION_MANAGE_GOALS = "MANAGE_GOALS";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final GoalDao goalDao;

    public GoalService() {
        this(new GoalDao());
    }

    public GoalService(GoalDao goalDao) {
        this.goalDao = Objects.requireNonNull(goalDao, "goalDao must not be null");
    }

    /**
     * Creates a new financial goal starting with zero saved amount and {@link GoalStatus#ACTIVE}.
     */
    public Goal createGoal(
            AppUser actor,
            String goalName,
            String description,
            BigDecimal targetAmount,
            LocalDate deadline
    ) {
        return createGoal(actor, goalName, description, targetAmount, deadline, false);
    }

    Goal createGoal(
            AppUser actor,
            String goalName,
            String description,
            BigDecimal targetAmount,
            LocalDate deadline,
            boolean simulateFailure
    ) {
        int userId = requireGoalOwnerId(actor);
        validateDeadline(deadline);

        Goal goal = new Goal(0, userId, goalName, description, targetAmount, deadline);
        return executeInTransaction("new goal for user " + userId, conn -> {
            goalDao.save(conn, goal);
            if (simulateFailure) {
                throw new IllegalStateException("Simulated failure after goal insert");
            }
            if (goal.getId() <= 0) {
                throw new DataAccessException("Goal insert did not yield a generated ID", null);
            }
            Goal persisted = goalDao.findByIdAndUserId(conn, goal.getId(), userId);
            if (persisted == null) {
                throw new DataAccessException(
                        "Persisted goal " + goal.getId() + " could not be reloaded for user " + userId, null);
            }
            return persisted;
        });
    }

    /**
     * Retrieves a goal owned by the authenticated user.
     *
     * @throws UnauthorizedAccessException if the goal does not exist or belongs to another user
     */
    public Goal getGoalById(AppUser actor, int goalId) {
        int userId = requireGoalOwnerId(actor);
        requirePositiveGoalId(goalId);

        Goal goal = goalDao.findByIdAndUserId(goalId, userId);
        if (goal == null) {
            throw new UnauthorizedAccessException(
                    "Goal " + goalId + " is not accessible for user " + userId);
        }
        return goal;
    }

    /**
     * Lists all goals belonging to the authenticated user.
     */
    public List<Goal> getGoalsByUser(AppUser actor) {
        int userId = requireGoalOwnerId(actor);
        return goalDao.findByUserId(userId);
    }

    /**
     * Updates editable details of an existing owned goal.
     * Completed goals become {@link GoalStatus#ACTIVE} again if target is raised above saved amount.
     * Unchanged historical deadlines do not block metadata updates; newly assigned or changed
     * deadlines must not be in the past.
     */
    public Goal updateGoal(
            AppUser actor,
            int goalId,
            String goalName,
            String description,
            BigDecimal targetAmount,
            LocalDate deadline
    ) {
        int userId = requireGoalOwnerId(actor);
        requirePositiveGoalId(goalId);
        String normalizedName = Goal.requireGoalName(goalName);
        String normalizedDescription = Goal.normalizeDescription(description);
        BigDecimal normalizedTarget = Goal.requirePositiveMonetaryAmount(targetAmount, "Target amount");

        return executeInTransaction("goal " + goalId, conn -> {
            Goal existing = goalDao.findByIdAndUserIdForUpdate(conn, goalId, userId);
            if (existing == null) {
                throw new UnauthorizedAccessException(
                        "Goal " + goalId + " is not accessible for user " + userId);
            }
            if (!Objects.equals(existing.getDeadline(), deadline)) {
                validateDeadline(deadline);
            }
            if (normalizedTarget.compareTo(existing.getSavedAmount()) < 0) {
                throw new IllegalArgumentException("Target amount cannot be less than saved amount");
            }

            int rows = goalDao.updateDetails(
                    conn, goalId, userId, normalizedName, normalizedDescription, normalizedTarget, deadline);
            if (rows != 1) {
                throw new DataAccessException(
                        "Goal " + goalId + " was not updated (rows affected: " + rows + ")", null);
            }
            return goalDao.findByIdAndUserId(conn, goalId, userId);
        });
    }

    /**
     * Atomically adds a positive savings contribution toward an active owned goal.
     */
    public Goal addSavings(AppUser actor, int goalId, BigDecimal contribution) {
        return addSavings(actor, goalId, contribution, false);
    }

    Goal addSavings(AppUser actor, int goalId, BigDecimal contribution, boolean simulateFailure) {
        int userId = requireGoalOwnerId(actor);
        requirePositiveGoalId(goalId);
        BigDecimal normalizedContribution =
                Goal.requirePositiveMonetaryAmount(contribution, "Savings contribution");

        return executeInTransaction("goal " + goalId, conn -> {
            Goal existing = goalDao.findByIdAndUserIdForUpdate(conn, goalId, userId);
            if (existing == null) {
                throw new UnauthorizedAccessException(
                        "Goal " + goalId + " is not accessible for user " + userId);
            }
            if (existing.getStatus() == GoalStatus.COMPLETED) {
                throw new IllegalStateException("Cannot contribute to a completed goal");
            }

            BigDecimal remaining = existing.getTargetAmount().subtract(existing.getSavedAmount());
            if (normalizedContribution.compareTo(remaining) > 0) {
                throw new IllegalArgumentException("Contribution exceeds remaining target amount");
            }

            int rows = goalDao.addSavings(conn, goalId, userId, normalizedContribution);
            if (rows != 1) {
                throw new DataAccessException(
                        "Goal " + goalId + " savings update failed (rows affected: " + rows + ")", null);
            }

            if (simulateFailure) {
                throw new IllegalStateException("Simulated failure after savings update");
            }

            return goalDao.findByIdAndUserId(conn, goalId, userId);
        });
    }

    /**
     * Calculates remaining amount needed to reach the goal target, bounded at {@code 0.00}.
     */
    public BigDecimal calculateRemainingAmount(Goal goal) {
        if (goal == null) {
            throw new IllegalArgumentException("Goal is required");
        }
        BigDecimal target = Goal.requirePositiveMonetaryAmount(goal.getTargetAmount(), "Target amount");
        BigDecimal saved = Goal.requireExactScale2(goal.getSavedAmount(), "Saved amount");
        BigDecimal remaining = target.subtract(saved);
        return remaining.signum() < 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY)
                : remaining;
    }

    /**
     * Calculates goal completion percentage rounded to 2 decimal places using {@link RoundingMode#HALF_UP}.
     */
    public BigDecimal calculateProgress(Goal goal) {
        if (goal == null) {
            throw new IllegalArgumentException("Goal is required");
        }
        BigDecimal target = Goal.requirePositiveMonetaryAmount(goal.getTargetAmount(), "Target amount");
        BigDecimal saved = Goal.requireExactScale2(goal.getSavedAmount(), "Saved amount");
        return saved.multiply(HUNDRED).divide(target, 2, RoundingMode.HALF_UP);
    }

    private int requireGoalOwnerId(AppUser actor) {
        AccessControl.require(actor, PERMISSION_MANAGE_GOALS);
        if (actor.getId() <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        return actor.getId();
    }

    private static void requirePositiveGoalId(int goalId) {
        if (goalId <= 0) {
            throw new IllegalArgumentException("Goal ID must be positive");
        }
    }

    private static void validateDeadline(LocalDate deadline) {
        if (deadline != null && deadline.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Deadline cannot be in the past");
        }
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
