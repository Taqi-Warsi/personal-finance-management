package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Budget;
import com.pfm.model.Expense;
import com.pfm.model.Role;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * Business logic, authorization, ownership enforcement, and transaction boundaries for expenses.
 */
public class ExpenseService {

    private static final String PERMISSION_TRACK_EXPENSES = "TRACK_EXPENSES";

    private final ExpenseDao expenseDao;
    private final BudgetDao budgetDao;
    private final UserDao userDao;

    public ExpenseService() {
        this(new ExpenseDao(), new BudgetDao(), new UserDao());
    }

    public ExpenseService(ExpenseDao expenseDao, BudgetDao budgetDao, UserDao userDao) {
        this.expenseDao = Objects.requireNonNull(expenseDao, "expenseDao must not be null");
        this.budgetDao = Objects.requireNonNull(budgetDao, "budgetDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
    }

    /**
     * Records an expense for the authenticated {@link Role#USER} and atomically increments any
     * matching monthly category budget's {@code spent_amount}.
     */
    public Budget addExpense(AppUser actor, Expense expense) throws InvalidBudgetException {
        return addExpense(actor, expense, false);
    }

    /**
     * Records an expense with optional simulated failure before budget update to demonstrate rollback.
     */
    public Budget addExpense(AppUser actor, Expense expense, boolean simulateFailure) throws InvalidBudgetException {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_TRACK_EXPENSES);
        if (expense != null && expense.getUserId() != 0 && expense.getUserId() != userId) {
            throw new UnauthorizedAccessException(
                    "Expense user ID " + expense.getUserId() + " does not match user ID " + userId);
        }
        validate(expense);
        expense.setUserId(userId);

        return executeInTransaction("expense for user " + userId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);

            String month = YearMonth.from(expense.getExpenseDate()).toString();
            Budget budget = budgetDao.findByUserCategoryMonthForUpdate(
                    conn, userId, expense.getCategory(), month);

            expenseDao.save(conn, expense);

            if (simulateFailure) {
                throw new IllegalStateException("Simulated failure after expense insert");
            }

            if (budget != null) {
                int rows = budgetDao.adjustSpent(conn, budget.getId(), expense.getAmount());
                if (rows != 1) {
                    throw new DataAccessException(
                            "Budget " + budget.getId() + " was not updated (rows affected: " + rows + ")", null);
                }
                budget.setSpentAmount(budget.getSpentAmount().add(expense.getAmount()));
            }
            return budget;
        });
    }

    /**
     * Retrieves a single expense owned by the authenticated {@link Role#USER}.
     */
    public Expense getExpenseById(AppUser actor, int expenseId) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_TRACK_EXPENSES);
        requirePositiveExpenseId(expenseId);

        return executeInTransaction("get expense " + expenseId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            Expense expense = expenseDao.findByIdAndUserId(conn, expenseId, userId);
            if (expense == null) {
                throw new UnauthorizedAccessException(
                        "Expense " + expenseId + " is not accessible for user " + userId);
            }
            return expense;
        });
    }

    /**
     * Lists all expenses belonging to the authenticated {@link Role#USER}, sorted deterministically.
     */
    public List<Expense> getExpensesByUser(AppUser actor) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_TRACK_EXPENSES);
        return executeInTransaction("list expenses for user " + userId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
            return expenseDao.findByUserId(conn, userId);
        });
    }

    /**
     * Lists expenses belonging to the authenticated {@link Role#USER} within [{@code startDate}, {@code endDate}].
     */
    public List<Expense> getExpensesByDateRange(AppUser actor, LocalDate startDate, LocalDate endDate) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_TRACK_EXPENSES);
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date");
        }
        return executeInTransaction(
                "list expenses for user " + userId + " between " + startDate + " and " + endDate,
                conn -> {
                    AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);
                    return expenseDao.findByUserIdAndDateRange(conn, userId, startDate, endDate);
                });
    }

    /**
     * Updates an existing expense owned by the authenticated {@link Role#USER} and synchronizes any matching
     * budget totals atomically within a single JDBC connection and transaction.
     */
    public Expense updateExpense(
            AppUser actor,
            int expenseId,
            Expense updatedExpense
    ) throws InvalidBudgetException {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_TRACK_EXPENSES);
        requirePositiveExpenseId(expenseId);
        if (updatedExpense != null && updatedExpense.getId() != 0 && updatedExpense.getId() != expenseId) {
            throw new IllegalArgumentException(
                    "Updated expense ID " + updatedExpense.getId()
                            + " does not match target expense ID " + expenseId);
        }
        if (updatedExpense != null && updatedExpense.getUserId() != 0 && updatedExpense.getUserId() != userId) {
            throw new UnauthorizedAccessException(
                    "Updated expense user ID " + updatedExpense.getUserId()
                            + " does not match user ID " + userId);
        }
        validate(updatedExpense);

        return executeInTransaction("expense " + expenseId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);

            Expense existing = expenseDao.findByIdAndUserIdForUpdate(conn, expenseId, userId);
            if (existing == null) {
                throw new UnauthorizedAccessException(
                        "Expense " + expenseId + " is not accessible for user " + userId);
            }

            BudgetKey oldKey = new BudgetKey(
                    userId,
                    existing.getCategory(),
                    YearMonth.from(existing.getExpenseDate()).toString());
            BudgetKey newKey = new BudgetKey(
                    userId,
                    updatedExpense.getCategory(),
                    YearMonth.from(updatedExpense.getExpenseDate()).toString());

            BigDecimal oldAmount = existing.getAmount();
            BigDecimal newAmount = updatedExpense.getAmount();

            boolean sameBudgetKey = oldKey.sameBudgetAs(newKey);
            Budget oldBudget;
            Budget newBudget;
            if (sameBudgetKey) {
                oldBudget = lockBudget(conn, oldKey);
                newBudget = oldBudget;
            } else if (oldKey.compareTo(newKey) <= 0) {
                oldBudget = lockBudget(conn, oldKey);
                newBudget = lockBudget(conn, newKey);
            } else {
                newBudget = lockBudget(conn, newKey);
                oldBudget = lockBudget(conn, oldKey);
            }

            int expenseRows = expenseDao.update(conn, expenseId, userId, updatedExpense);
            if (expenseRows != 1) {
                throw new DataAccessException(
                        "Expense " + expenseId + " for user " + userId
                                + " was not updated (rows affected: " + expenseRows + ")",
                        null);
            }

            if (sameBudgetKey || (oldBudget != null && newBudget != null && oldBudget.getId() == newBudget.getId())) {
                if (oldBudget != null) {
                    applyBudgetDelta(conn, oldBudget.getId(), newAmount.subtract(oldAmount));
                }
            } else if (oldKey.compareTo(newKey) <= 0) {
                if (oldBudget != null) {
                    applyBudgetDelta(conn, oldBudget.getId(), oldAmount.negate());
                }
                if (newBudget != null) {
                    applyBudgetDelta(conn, newBudget.getId(), newAmount);
                }
            } else {
                if (newBudget != null) {
                    applyBudgetDelta(conn, newBudget.getId(), newAmount);
                }
                if (oldBudget != null) {
                    applyBudgetDelta(conn, oldBudget.getId(), oldAmount.negate());
                }
            }

            updatedExpense.setId(expenseId);
            updatedExpense.setUserId(userId);
            return updatedExpense;
        });
    }

    /**
     * Deletes an existing expense owned by the authenticated {@link Role#USER} and reverses its amount from
     * any matching budget atomically within a single JDBC connection and transaction.
     */
    public void deleteExpense(AppUser actor, int expenseId) {
        int userId = AccessControl.requireActor(actor, Role.USER, PERMISSION_TRACK_EXPENSES);
        requirePositiveExpenseId(expenseId);

        executeInTransaction("expense " + expenseId, conn -> {
            AccessControl.verifyPersistedActor(userDao, conn, userId, Role.USER);

            Expense existing = expenseDao.findByIdAndUserIdForUpdate(conn, expenseId, userId);
            if (existing == null) {
                throw new UnauthorizedAccessException(
                        "Expense " + expenseId + " is not accessible for user " + userId);
            }

            BudgetKey budgetKey = new BudgetKey(
                    userId,
                    existing.getCategory(),
                    YearMonth.from(existing.getExpenseDate()).toString());
            Budget budget = lockBudget(conn, budgetKey);

            int affected = expenseDao.delete(conn, expenseId, userId);
            if (affected != 1) {
                throw new DataAccessException(
                        "Expense " + expenseId + " for user " + userId
                                + " was not deleted (rows affected: " + affected + ")",
                        null);
            }

            if (budget != null) {
                applyBudgetDelta(conn, budget.getId(), existing.getAmount().negate());
            }
            return null;
        });
    }

    private static void requirePositiveExpenseId(int expenseId) {
        if (expenseId <= 0) {
            throw new IllegalArgumentException("Expense ID must be positive");
        }
    }

    private Budget lockBudget(Connection conn, BudgetKey key) {
        return budgetDao.findByUserCategoryMonthForUpdate(conn, key.userId(), key.category(), key.month());
    }

    private void applyBudgetDelta(Connection conn, int budgetId, BigDecimal delta) {
        if (delta.signum() == 0) {
            return;
        }
        int rows = budgetDao.adjustSpent(conn, budgetId, delta);
        if (rows != 1) {
            throw new DataAccessException(
                    "Budget " + budgetId + " was not updated (rows affected: " + rows + ")", null);
        }
    }

    private record BudgetKey(int userId, String category, String month) implements Comparable<BudgetKey> {
        boolean sameBudgetAs(BudgetKey other) {
            return this.userId == other.userId
                    && this.category.equalsIgnoreCase(other.category)
                    && this.month.equals(other.month);
        }

        @Override
        public int compareTo(BudgetKey other) {
            int cmp = Integer.compare(this.userId, other.userId);
            if (cmp != 0) {
                return cmp;
            }
            cmp = this.category.compareToIgnoreCase(other.category);
            if (cmp != 0) {
                return cmp;
            }
            cmp = this.category.compareTo(other.category);
            if (cmp != 0) {
                return cmp;
            }
            return this.month.compareTo(other.month);
        }
    }

    private void validate(Expense expense) throws InvalidBudgetException {
        if (expense == null) {
            throw new InvalidBudgetException("Expense is required");
        }
        try {
            expense.validate();
        } catch (IllegalArgumentException e) {
            throw new InvalidBudgetException(e.getMessage());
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
