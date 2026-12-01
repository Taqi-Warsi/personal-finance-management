package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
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

        try (Connection conn = DBConnectionUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String month = YearMonth.from(expense.getExpenseDate()).toString();
                Budget budget = budgetDao.findByUserCategoryMonthForUpdate(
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

                conn.commit();
                return budget;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();     // undo both writes
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Transaction failed", e);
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
