package com.pfm.dao;

import com.pfm.exception.DataAccessException;
import com.pfm.model.Expense;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class ExpenseDao implements Dao<Expense> {

    private static final String INSERT =
            "INSERT INTO expenses (user_id, category, amount, expense_date, note) VALUES (?, ?, ?, ?, ?)";
    private static final String SELECT_BY_ID = "SELECT * FROM expenses WHERE id = ?";
    private static final String SELECT_BY_ID_AND_USER =
            "SELECT * FROM expenses WHERE id = ? AND user_id = ?";
    private static final String SELECT_BY_ID_AND_USER_FOR_UPDATE =
            SELECT_BY_ID_AND_USER + " FOR UPDATE";
    private static final String SELECT_BY_USER = "SELECT * FROM expenses WHERE user_id = ?";
    private static final String SELECT_BY_USER_ORDERED =
            "SELECT * FROM expenses WHERE user_id = ? ORDER BY expense_date ASC, id ASC";
    private static final String SELECT_BY_USER_AND_DATE_RANGE =
            "SELECT * FROM expenses WHERE user_id = ? AND expense_date >= ? AND expense_date <= ? "
                    + "ORDER BY expense_date ASC, id ASC";
    private static final String SELECT_ALL = "SELECT * FROM expenses";
    private static final String SUM_BY_USER_CATEGORY_MONTH =
            "SELECT COALESCE(SUM(amount), 0) FROM expenses "
                    + "WHERE user_id = ? AND category = ? AND expense_date >= ? AND expense_date < ?";
    private static final String UPDATE =
            "UPDATE expenses SET category = ?, amount = ?, expense_date = ?, note = ? WHERE id = ?";
    private static final String UPDATE_BY_ID_AND_USER =
            "UPDATE expenses SET category = ?, amount = ?, expense_date = ?, note = ? WHERE id = ? AND user_id = ?";
    private static final String DELETE = "DELETE FROM expenses WHERE id = ?";
    private static final String DELETE_BY_ID_AND_USER =
            "DELETE FROM expenses WHERE id = ? AND user_id = ?";

    @Override
    public void save(Expense expense) {
        if (expense == null) {
            throw new IllegalArgumentException("Expense is required");
        }
        try (Connection conn = DBConnectionUtil.getConnection()) {
            save(conn, expense);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save expense", e);
        }
    }

    // Uses a connection supplied by the caller so it can join a transaction
    public void save(Connection conn, Expense expense) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (expense == null) {
            throw new IllegalArgumentException("Expense is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, expense.getUserId());
            ps.setString(2, expense.getCategory());
            ps.setBigDecimal(3, expense.getAmount());
            ps.setDate(4, Date.valueOf(expense.getExpenseDate()));
            ps.setString(5, expense.getNote());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    expense.setId(keys.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save expense", e);
        }
    }

    @Override
    public Expense findById(int id) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findById(conn, id);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find expense " + id, e);
        }
    }

    /**
     * Transaction-aware lookup by expense ID using a caller-supplied connection.
     */
    public Expense findById(Connection conn, int expenseId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID)) {
            ps.setInt(1, expenseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find expense " + expenseId, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped lookup without row locking.
     */
    public Expense findByIdAndUserId(Connection conn, int expenseId, int userId) {
        return findByIdAndUser(conn, SELECT_BY_ID_AND_USER, expenseId, userId);
    }

    /**
     * Transaction-aware, ownership-scoped lookup that acquires a row lock (FOR UPDATE)
     * before reading the original expense fields for a mutation.
     */
    public Expense findByIdAndUserIdForUpdate(Connection conn, int expenseId, int userId) {
        return findByIdAndUser(conn, SELECT_BY_ID_AND_USER_FOR_UPDATE, expenseId, userId);
    }

    private Expense findByIdAndUser(Connection conn, String sql, int expenseId, int userId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, expenseId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to find expense " + expenseId + " for user " + userId, e);
        }
    }

    /**
     * Transaction-aware sum of existing expense amounts for a user, category, and {@code YYYY-MM} month.
     * Uses a caller-supplied connection and never closes, commits, or rolls back {@code conn}.
     */
    public BigDecimal sumAmountByUserCategoryMonth(Connection conn, int userId, String category, String month) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Expense category is required");
        }
        if (month == null || month.isBlank()) {
            throw new IllegalArgumentException("Month is required");
        }
        final YearMonth ym;
        try {
            ym = YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Month must look like 2026-10");
        }
        try (PreparedStatement ps = conn.prepareStatement(SUM_BY_USER_CATEGORY_MONTH)) {
            ps.setInt(1, userId);
            ps.setString(2, category);
            ps.setDate(3, Date.valueOf(ym.atDay(1)));
            ps.setDate(4, Date.valueOf(ym.plusMonths(1).atDay(1)));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to sum expenses for user " + userId + ", category " + category + ", month " + month, e);
        }
    }

    public List<Expense> findByUserId(int userId) {
        List<Expense> list = new ArrayList<>();
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_USER)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list expenses for user " + userId, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped lookup of all expenses for {@code userId}
     * sorted deterministically by {@code expense_date ASC, id ASC}.
     */
    public List<Expense> findByUserId(Connection conn, int userId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        List<Expense> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_USER_ORDERED)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list expenses for user " + userId, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped lookup of expenses within an inclusive date range
     * [{@code startDate}, {@code endDate}], sorted deterministically by {@code expense_date ASC, id ASC}.
     */
    public List<Expense> findByUserIdAndDateRange(
            Connection conn,
            int userId,
            LocalDate startDate,
            LocalDate endDate
    ) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date");
        }
        List<Expense> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_USER_AND_DATE_RANGE)) {
            ps.setInt(1, userId);
            ps.setDate(2, Date.valueOf(startDate));
            ps.setDate(3, Date.valueOf(endDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to list expenses for user " + userId + " between " + startDate + " and " + endDate,
                    e);
        }
    }

    @Override
    public List<Expense> findAll() {
        List<Expense> list = new ArrayList<>();
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list expenses", e);
        }
    }

    /**
     * Preserved for {@link Dao} interface compatibility only.
     * Normal application workflows must call {@code ExpenseService.updateExpense(...)}
     * so budget totals stay synchronized within a transaction.
     */
    @Override
    public void update(Expense expense) {
        if (expense == null) {
            throw new IllegalArgumentException("Expense is required");
        }
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPDATE)) {
            ps.setString(1, expense.getCategory());
            ps.setBigDecimal(2, expense.getAmount());
            ps.setDate(3, Date.valueOf(expense.getExpenseDate()));
            ps.setString(4, expense.getNote());
            ps.setInt(5, expense.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update expense " + expense.getId(), e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped update using explicit authoritative identifiers.
     * Does not update {@code user_id} and does not close, commit, or roll back {@code conn}.
     */
    public int update(Connection conn, int expenseId, int userId, Expense expense) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (expense == null) {
            throw new IllegalArgumentException("Expense is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_BY_ID_AND_USER)) {
            ps.setString(1, expense.getCategory());
            ps.setBigDecimal(2, expense.getAmount());
            ps.setDate(3, Date.valueOf(expense.getExpenseDate()));
            ps.setString(4, expense.getNote());
            ps.setInt(5, expenseId);
            ps.setInt(6, userId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to update expense " + expenseId + " for user " + userId, e);
        }
    }

    /**
     * Preserved for {@link Dao} interface compatibility only.
     * Normal application workflows must call {@code ExpenseService.deleteExpense(...)}
     * so budget totals stay synchronized within a transaction.
     */
    @Override
    public void delete(int id) {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete expense " + id, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped delete using explicit authoritative identifiers.
     * Does not close, commit, or roll back {@code conn}.
     */
    public int delete(Connection conn, int expenseId, int userId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(DELETE_BY_ID_AND_USER)) {
            ps.setInt(1, expenseId);
            ps.setInt(2, userId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to delete expense " + expenseId + " for user " + userId, e);
        }
    }

    private Expense mapRow(ResultSet rs) throws SQLException {
        return new Expense(
                rs.getInt("id"),
                rs.getInt("user_id"),
                rs.getString("category"),
                rs.getBigDecimal("amount"),
                rs.getDate("expense_date").toLocalDate(),
                rs.getString("note"));
    }
}