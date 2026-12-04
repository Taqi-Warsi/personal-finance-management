package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Budget;
import com.pfm.model.Role;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * Business logic, authorization, ownership enforcement, and transaction boundaries for budgets.
 */
public class BudgetService {

    private static final String PERMISSION_SET_BUDGETS = "SET_BUDGETS";
    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    private final BudgetDao budgetDao;
    private final ExpenseDao expenseDao;
    private final UserDao userDao;

    public BudgetService() {
        this(new BudgetDao(), new ExpenseDao(), new UserDao());
    }

    public BudgetService(BudgetDao budgetDao, ExpenseDao expenseDao, UserDao userDao) {
        this.budgetDao = Objects.requireNonNull(budgetDao, "budgetDao must not be null");
        this.expenseDao = Objects.requireNonNull(expenseDao, "expenseDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
    }

    /**
     * Creates a monthly category budget for the authenticated {@link Role#USER}
     * and backfills {@code spent_amount} from any pre-existing matching expenses.
     */
    public Budget createBudget(AppUser actor, String category, String month, BigDecimal limit)
            throws InvalidBudgetException {
        return createBudget(actor, category, month, limit, false);
    }

    Budget createBudget(
            AppUser actor,
            String category,
            String month,
            BigDecimal limit,
            boolean simulateFailure
    ) throws InvalidBudgetException {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_SET_BUDGETS);
        Budget budget;
        try {
            budget = new Budget(0, userId, category, month, limit);
        } catch (IllegalArgumentException e) {
            throw new InvalidBudgetException(e.getMessage());
        }

        try {
            // Use READ COMMITTED for createBudget so verifyPersistedActor's initial SELECT on users
            // does not freeze a REPEATABLE READ snapshot before budgetDao.save acquires/waits on uq_budget;
            // sumAmountByUserCategoryMonth must observe expenses committed by concurrent writers that
            // released their gap lock right before budgetDao.save succeeded.
            return executeInTransaction(
                    "create budget for user " + userId,
                    Connection.TRANSACTION_READ_COMMITTED,
                    conn -> {
                AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);

                // Insert the budget row first (acquiring the row X-lock on uq_budget) before summing
                // existing expenses, preventing AB-BA deadlocks with concurrent ExpenseService writes.
                budgetDao.save(conn, budget);
                BigDecimal existingSpent = expenseDao.sumAmountByUserCategoryMonth(
                        conn, userId, budget.getCategory(), budget.getMonth());
                if (existingSpent.signum() > 0) {
                    int rows = budgetDao.adjustSpent(conn, budget.getId(), existingSpent);
                    if (rows != 1) {
                        throw new DataAccessException(
                                "Budget " + budget.getId() + " was not updated (rows affected: " + rows + ")",
                                null);
                    }
                    budget.setSpentAmount(existingSpent);
                }

                if (simulateFailure) {
                    throw new IllegalStateException("Simulated failure after budget creation");
                }

                Budget persisted = budgetDao.findByIdAndUserId(conn, budget.getId(), userId);
                return persisted != null ? persisted : budget;
            });
        } catch (DataAccessException dae) {
            if (isDuplicateKey(dae)) {
                InvalidBudgetException dupEx = new InvalidBudgetException(
                        "A budget for " + budget.getCategory() + " in " + budget.getMonth() + " already exists");
                dupEx.initCause(dae);
                throw dupEx;
            }
            throw dae;
        }
    }

    /**
     * Retrieves a single budget owned by the authenticated {@link Role#USER}.
     */
    public Budget getBudgetById(AppUser actor, int budgetId) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_SET_BUDGETS);
        requirePositiveBudgetId(budgetId);

        return executeInTransaction("get budget " + budgetId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            Budget budget = budgetDao.findByIdAndUserId(conn, budgetId, userId);
            if (budget == null) {
                throw new UnauthorizedAccessException(
                        "Budget " + budgetId + " is not accessible for user " + userId);
            }
            return budget;
        });
    }

    /**
     * Lists all budgets belonging to the authenticated {@link Role#USER}, sorted deterministically.
     */
    public List<Budget> getBudgetsByUser(AppUser actor) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_SET_BUDGETS);
        return executeInTransaction("list budgets for user " + userId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            return budgetDao.findByUserId(conn, userId);
        });
    }

    /**
     * Lists budgets belonging to the authenticated {@link Role#USER} for a specific {@link YearMonth}.
     */
    public List<Budget> getBudgetsByMonth(AppUser actor, YearMonth month) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_SET_BUDGETS);
        if (month == null) {
            throw new IllegalArgumentException("Budget month is required");
        }
        String monthStr = month.toString();
        return executeInTransaction("list budgets for user " + userId + " month " + monthStr, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            return budgetDao.findByUserIdAndMonthRange(conn, userId, monthStr, monthStr);
        });
    }

    /**
     * Updates {@code limit_amount} on an owned budget while preserving {@code spent_amount}.
     */
    public Budget updateBudgetLimit(AppUser actor, int budgetId, BigDecimal newLimit)
            throws InvalidBudgetException {
        return updateBudgetLimit(actor, budgetId, newLimit, false);
    }

    Budget updateBudgetLimit(AppUser actor, int budgetId, BigDecimal newLimit, boolean simulateFailure)
            throws InvalidBudgetException {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_SET_BUDGETS);
        requirePositiveBudgetId(budgetId);
        final BigDecimal validatedLimit;
        try {
            validatedLimit = Budget.requireLimit(newLimit);
        } catch (IllegalArgumentException e) {
            throw new InvalidBudgetException(e.getMessage());
        }

        return executeInTransaction("update budget " + budgetId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            Budget existing = budgetDao.findByIdAndUserIdForUpdate(conn, budgetId, userId);
            if (existing == null) {
                throw new UnauthorizedAccessException(
                        "Budget " + budgetId + " is not accessible for user " + userId);
            }
            int rows = budgetDao.updateLimitByIdAndUserId(conn, budgetId, userId, validatedLimit);
            if (rows != 1) {
                throw new DataAccessException(
                        "Budget " + budgetId + " was not updated (rows affected: " + rows + ")", null);
            }
            if (simulateFailure) {
                throw new IllegalStateException("Simulated failure after budget limit update");
            }
            return budgetDao.findByIdAndUserId(conn, budgetId, userId);
        });
    }

    /**
     * Deletes an owned budget record without deleting any underlying expenses.
     */
    public void deleteBudget(AppUser actor, int budgetId) {
        deleteBudget(actor, budgetId, false);
    }

    void deleteBudget(AppUser actor, int budgetId, boolean simulateFailure) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_SET_BUDGETS);
        requirePositiveBudgetId(budgetId);

        executeInTransaction("delete budget " + budgetId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            Budget existing = budgetDao.findByIdAndUserIdForUpdate(conn, budgetId, userId);
            if (existing == null) {
                throw new UnauthorizedAccessException(
                        "Budget " + budgetId + " is not accessible for user " + userId);
            }
            int rows = budgetDao.deleteByIdAndUserId(conn, budgetId, userId);
            if (rows != 1) {
                throw new DataAccessException(
                        "Budget " + budgetId + " was not deleted (rows affected: " + rows + ")", null);
            }
            if (simulateFailure) {
                throw new IllegalStateException("Simulated failure after budget deletion");
            }
            return null;
        });
    }

    private static void requirePositiveBudgetId(int budgetId) {
        if (budgetId <= 0) {
            throw new IllegalArgumentException("Budget ID must be positive");
        }
    }

    private static boolean isDuplicateKey(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getErrorCode() == MYSQL_DUPLICATE_ENTRY) {
                return true;
            }
        }
        return false;
    }

    @FunctionalInterface
    private interface TransactionWork<T> {
        T execute(Connection conn) throws SQLException;
    }

    private <T> T executeInTransaction(String targetLabel, TransactionWork<T> work) {
        return executeInTransaction(targetLabel, null, work);
    }

    private <T> T executeInTransaction(
            String targetLabel,
            Integer transactionIsolation,
            TransactionWork<T> work
    ) {
        boolean committed = false;
        T result = null;
        try (Connection conn = DBConnectionUtil.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            int originalIsolation = conn.getTransactionIsolation();
            boolean isolationChanged = false;
            boolean commitAttempted = false;
            boolean rolledBack = false;
            Throwable primaryError = null;
            try {
                if (transactionIsolation != null && originalIsolation != transactionIsolation) {
                    conn.setTransactionIsolation(transactionIsolation);
                    isolationChanged = true;
                }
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
                boolean safeToRestore = committed || (!commitAttempted && rolledBack);
                if (safeToRestore && originalAutoCommit) {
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
                if (safeToRestore && isolationChanged) {
                    try {
                        conn.setTransactionIsolation(originalIsolation);
                    } catch (SQLException isolationEx) {
                        if (primaryError != null) {
                            primaryError.addSuppressed(isolationEx);
                        } else if (committed) {
                            System.err.println("Post-commit transaction isolation restoration warning for "
                                    + targetLabel + ": " + isolationEx.getMessage());
                        } else {
                            throw isolationEx;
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
