package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.model.Budget;

import java.math.BigDecimal;
import java.sql.SQLException;

public class BudgetService {

    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    private final BudgetDao budgetDao = new BudgetDao();

    // One budget per user, category and month. The UNIQUE constraint in the database is
    // the real guard (it also protects against two requests racing); this method just
    // turns its error into a message a user can understand.
    public Budget createBudget(int userId, String category, String month, BigDecimal limit)
            throws InvalidBudgetException {
        Budget budget;
        try {
            budget = new Budget(0, userId, category, month, limit);   // validates the input
        } catch (IllegalArgumentException e) {
            throw new InvalidBudgetException(e.getMessage());
        }

        try {
            budgetDao.save(budget);
        } catch (DataAccessException e) {
            if (isDuplicateKey(e)) {
                throw new InvalidBudgetException("A budget for " + budget.getCategory()
                        + " in " + budget.getMonth() + " already exists");
            }
            throw e;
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
