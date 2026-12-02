package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.model.Budget;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

public class BudgetService {

    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    private final BudgetDao budgetDao = new BudgetDao();
    private final ExpenseDao expenseDao = new ExpenseDao();

    // One budget per user, category and month. The UNIQUE constraint in the database is
    // the real guard (it also protects against two requests racing); this method just
    // turns its error into a message a user can understand.
    // Inserts the budget row first (acquiring the row X-lock on uq_budget) before summing
    // existing expenses, so concurrent expense mutations block on budgets rather than
    // creating an AB-BA deadlock across expenses -> budgets vs budgets -> expenses.
    public Budget createBudget(int userId, String category, String month, BigDecimal limit)
            throws InvalidBudgetException {
        Budget budget;
        try {
            budget = new Budget(0, userId, category, month, limit);   // validates the input
        } catch (IllegalArgumentException e) {
            throw new InvalidBudgetException(e.getMessage());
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
                if (e instanceof DataAccessException dae && isDuplicateKey(dae)) {
                    InvalidBudgetException dupEx = new InvalidBudgetException(
                            "A budget for " + budget.getCategory() + " in " + budget.getMonth() + " already exists");
                    dupEx.initCause(dae);
                    primaryError = dupEx;
                    throw dupEx;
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
                            System.err.println("Post-commit auto-commit restoration warning for budget "
                                    + budget.getId() + ": " + autoCommitEx.getMessage());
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
            System.err.println("Post-commit connection cleanup warning for budget "
                    + budget.getId() + ": " + e.getMessage());
        }
        return budget;
    }

    private static boolean isDuplicateKey(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getErrorCode() == MYSQL_DUPLICATE_ENTRY) {
                return true;
            }
        }
        return false;
    }
}
