package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Budget;
import com.pfm.model.Expense;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.YearMonth;

public class ExpenseService {

    private final ExpenseDao expenseDao = new ExpenseDao();
    private final BudgetDao budgetDao = new BudgetDao();

    public Budget addExpense(Expense expense) throws InvalidBudgetException {
        return addExpense(expense, false);
    }

    // Demonstrates: transaction management (setAutoCommit / commit / rollback).
    //
    // An expense is a fact about what the user really spent, so it is ALWAYS recorded when
    // it is valid, even if it pushes the budget over its limit. The returned Budget lets the
    // caller check budget.isExceeded() and show a warning.
    //
    // Concurrency: the budget row is locked with SELECT ... FOR UPDATE, so two simultaneous
    // expenses for the same budget run one after the other inside the database. This works
    // across threads, application instances and other database clients, which a Java
    // synchronized block could not guarantee.
    //
    // simulateFailure exists only so the rollback can be demonstrated.
    // Returns the updated budget, or null if the user has no budget for this category/month.
    public Budget addExpense(Expense expense, boolean simulateFailure) throws InvalidBudgetException {
        validate(expense);

        boolean committed = false;
        Budget budget = null;
        try (Connection conn = DBConnectionUtil.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            boolean commitAttempted = false;
            boolean rolledBack = false;
            Throwable primaryError = null;
            try {
                if (originalAutoCommit) {
                    conn.setAutoCommit(false);
                }

                String month = YearMonth.from(expense.getExpenseDate()).toString();
                budget = budgetDao.findByUserCategoryMonthForUpdate(
                        conn, expense.getUserId(), expense.getCategory(), month);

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

                commitAttempted = true;
                conn.commit();
                committed = true;
            } catch (SQLException | RuntimeException e) {
                primaryError = e;
                if (!committed) {
                    try {
                        conn.rollback();     // undo both writes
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
                            System.err.println("Post-commit auto-commit restoration warning for expense "
                                    + expense.getId() + ": " + autoCommitEx.getMessage());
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
            System.err.println("Post-commit connection cleanup warning for expense "
                    + expense.getId() + ": " + e.getMessage());
        }
        return budget;
    }

    /**
     * Updates an existing expense owned by {@code userId} and synchronizes any matching
     * budget totals atomically within a single JDBC connection and transaction.
     */
    public Expense updateExpense(
            int userId,
            int expenseId,
            Expense updatedExpense
    ) throws InvalidBudgetException {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        if (expenseId <= 0) {
            throw new IllegalArgumentException("Expense ID must be positive");
        }
        validate(updatedExpense);

        if (updatedExpense.getId() != 0 && updatedExpense.getId() != expenseId) {
            throw new IllegalArgumentException(
                    "Updated expense ID " + updatedExpense.getId()
                            + " does not match target expense ID " + expenseId);
        }
        if (updatedExpense.getUserId() != 0 && updatedExpense.getUserId() != userId) {
            throw new UnauthorizedAccessException(
                    "Updated expense user ID " + updatedExpense.getUserId()
                            + " does not match user ID " + userId);
        }

        boolean committed = false;
        try (Connection conn = DBConnectionUtil.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            boolean commitAttempted = false;
            boolean rolledBack = false;
            Throwable primaryError = null;
            try {
                if (originalAutoCommit) {
                    conn.setAutoCommit(false);
                }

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

                commitAttempted = true;
                conn.commit();
                committed = true;

                updatedExpense.setId(expenseId);
                updatedExpense.setUserId(userId);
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
                            System.err.println("Post-commit auto-commit restoration warning for expense "
                                    + expenseId + ": " + autoCommitEx.getMessage());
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
            System.err.println("Post-commit connection cleanup warning for expense "
                    + expenseId + ": " + e.getMessage());
        }
        return updatedExpense;
    }

    /**
     * Deletes an existing expense owned by {@code userId} and reverses its amount from
     * any matching budget atomically within a single JDBC connection and transaction.
     */
    public void deleteExpense(int userId, int expenseId) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        if (expenseId <= 0) {
            throw new IllegalArgumentException("Expense ID must be positive");
        }

        boolean committed = false;
        try (Connection conn = DBConnectionUtil.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            boolean commitAttempted = false;
            boolean rolledBack = false;
            Throwable primaryError = null;
            try {
                if (originalAutoCommit) {
                    conn.setAutoCommit(false);
                }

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
                            System.err.println("Post-commit auto-commit restoration warning for expense "
                                    + expenseId + ": " + autoCommitEx.getMessage());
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
            System.err.println("Post-commit connection cleanup warning for expense "
                    + expenseId + ": " + e.getMessage());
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

    // Normalises the input (trimmed category, two decimal places) so it matches what the
    // database stores and what the budget lookup compares against.
    private void validate(Expense expense) throws InvalidBudgetException {
        if (expense == null) {
            throw new InvalidBudgetException("Expense is required");
        }
        BigDecimal amount = expense.getAmount() == null
                ? null
                : expense.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidBudgetException("Expense amount must be positive");
        }
        if (expense.getCategory() == null || expense.getCategory().isBlank()) {
            throw new InvalidBudgetException("Expense category is required");
        }
        if (expense.getExpenseDate() == null) {
            throw new InvalidBudgetException("Expense date is required");
        }
        expense.setAmount(amount);
        expense.setCategory(expense.getCategory().trim());
    }
}
