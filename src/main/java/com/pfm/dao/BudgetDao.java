package com.pfm.dao;

import com.pfm.exception.DataAccessException;
import com.pfm.model.Budget;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.sql.*;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class BudgetDao implements Dao<Budget> {

    private static final String INSERT =
            "INSERT INTO budgets (user_id, category, month, limit_amount, spent_amount) VALUES (?, ?, ?, ?, ?)";
    private static final String SELECT_BY_ID = "SELECT * FROM budgets WHERE id = ?";
    private static final String SELECT_BY_ID_FOR_UPDATE = SELECT_BY_ID + " FOR UPDATE";
    private static final String SELECT_BY_ID_AND_USER =
            "SELECT * FROM budgets WHERE id = ? AND user_id = ?";
    private static final String SELECT_BY_ID_AND_USER_FOR_UPDATE =
            SELECT_BY_ID_AND_USER + " FOR UPDATE";
    private static final String SELECT_BY_USER_ORDERED =
            "SELECT * FROM budgets WHERE user_id = ? ORDER BY month ASC, category ASC, id ASC";
    private static final String SELECT_BY_USER_AND_MONTH_RANGE =
            "SELECT * FROM budgets WHERE user_id = ? AND month >= ? AND month <= ? "
                    + "ORDER BY month ASC, category ASC, id ASC";
    private static final String SELECT_ALL = "SELECT * FROM budgets";
    private static final String SELECT_BY_KEY =
            "SELECT * FROM budgets WHERE user_id = ? AND category = ? AND month = ?";
    // FOR UPDATE locks the matching row until the transaction commits or rolls back,
    // so concurrent expense inserts for the same budget queue up instead of racing.
    private static final String SELECT_BY_KEY_FOR_UPDATE = SELECT_BY_KEY + " FOR UPDATE";
    private static final String UPDATE =
            "UPDATE budgets SET category = ?, month = ?, limit_amount = ?, spent_amount = ? WHERE id = ?";
    private static final String UPDATE_LIMIT_BY_ID_AND_USER =
            "UPDATE budgets SET limit_amount = ? WHERE id = ? AND user_id = ?";
    private static final String ADJUST_SPENT =
            "UPDATE budgets SET spent_amount = spent_amount + ? WHERE id = ? AND spent_amount + ? >= 0";
    private static final String DELETE = "DELETE FROM budgets WHERE id = ?";
    private static final String DELETE_BY_ID_AND_USER =
            "DELETE FROM budgets WHERE id = ? AND user_id = ?";

    @Override
    public void save(Budget budget) {
        if (budget == null) {
            throw new IllegalArgumentException("Budget is required");
        }
        try (Connection conn = DBConnectionUtil.getConnection()) {
            save(conn, budget);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save budget", e);
        }
    }

    /**
     * Transaction-aware insert using a caller-supplied connection.
     * Does not close, commit, or roll back {@code conn}.
     */
    public void save(Connection conn, Budget budget) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (budget == null) {
            throw new IllegalArgumentException("Budget is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, budget.getUserId());
            ps.setString(2, budget.getCategory());
            ps.setString(3, budget.getMonth());
            ps.setBigDecimal(4, budget.getLimitAmount());
            ps.setBigDecimal(5, budget.getSpentAmount());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    budget.setId(keys.getInt(1));
                }
            }
        } catch (SQLException e) {
            // The cause is kept, so BudgetService can detect a duplicate-key error (code 1062)
            throw new DataAccessException("Failed to save budget", e);
        }
    }

    @Override
    public Budget findById(int id) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findById(conn, id);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find budget " + id, e);
        }
    }

    /**
     * Transaction-aware lookup by budget ID using a caller-supplied connection.
     */
    public Budget findById(Connection conn, int id) {
        return findById(conn, SELECT_BY_ID, id);
    }

    private Budget findById(Connection conn, String sql, int id) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find budget " + id, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped lookup without row locking.
     */
    public Budget findByIdAndUserId(Connection conn, int budgetId, int userId) {
        return findByIdAndUser(conn, SELECT_BY_ID_AND_USER, budgetId, userId);
    }

    /**
     * Transaction-aware, ownership-scoped lookup acquiring a row lock ({@code FOR UPDATE}).
     */
    public Budget findByIdAndUserIdForUpdate(Connection conn, int budgetId, int userId) {
        return findByIdAndUser(conn, SELECT_BY_ID_AND_USER_FOR_UPDATE, budgetId, userId);
    }

    private Budget findByIdAndUser(Connection conn, String sql, int budgetId, int userId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, budgetId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to find budget " + budgetId + " for user " + userId, e);
        }
    }

    public List<Budget> findByUserId(int userId) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findByUserId(conn, userId);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list budgets for user " + userId, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped lookup of all budgets for {@code userId}.
     */
    public List<Budget> findByUserId(Connection conn, int userId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        List<Budget> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_USER_ORDERED)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list budgets for user " + userId, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped lookup of budgets within an inclusive
     * {@code YYYY-MM} month range [{@code startMonth}, {@code endMonth}].
     */
    public List<Budget> findByUserIdAndMonthRange(
            Connection conn,
            int userId,
            String startMonth,
            String endMonth
    ) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        YearMonth start = parseYearMonth(startMonth, "Start month");
        YearMonth end = parseYearMonth(endMonth, "End month");
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("Start month cannot be after end month");
        }
        List<Budget> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_USER_AND_MONTH_RANGE)) {
            ps.setInt(1, userId);
            ps.setString(2, start.toString());
            ps.setString(3, end.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to list budgets for user " + userId + " between " + startMonth + " and " + endMonth,
                    e);
        }
    }

    private static YearMonth parseYearMonth(String month, String fieldName) {
        if (month == null || month.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(fieldName + " must look like 2026-10");
        }
    }

    // Transaction-aware, no lock: for read-only lookups on the caller's connection
    public Budget findByUserCategoryMonth(Connection conn, int userId, String category, String month) {
        return findByKey(conn, SELECT_BY_KEY, userId, category, month);
    }

    // Transaction-aware, WITH a row lock: use inside a transaction that will modify the budget
    public Budget findByUserCategoryMonthForUpdate(Connection conn, int userId, String category, String month) {
        return findByKey(conn, SELECT_BY_KEY_FOR_UPDATE, userId, category, month);
    }

    private Budget findByKey(Connection conn, String sql, int userId, String category, String month) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Budget category is required");
        }
        if (month == null || month.isBlank()) {
            throw new IllegalArgumentException("Budget month is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, category);
            ps.setString(3, month);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to look up budget", e);
        }
    }

    /**
     * Transaction-aware budget spending adjustment using database-side BigDecimal arithmetic.
     * Skips the SQL update and returns {@code 0} when {@code delta} is zero.
     * For non-zero deltas, requires exactly one row to be updated and prevents
     * {@code spent_amount} from dropping below zero; distinguishes missing budgets
     * from insufficient stored spending and throws {@link DataAccessException} on failure.
     */
    public int adjustSpent(Connection conn, int budgetId, BigDecimal delta) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (delta == null) {
            throw new IllegalArgumentException("Adjustment delta is required");
        }
        if (delta.signum() == 0) {
            return 0;
        }
        try (PreparedStatement ps = conn.prepareStatement(ADJUST_SPENT)) {
            ps.setBigDecimal(1, delta);
            ps.setInt(2, budgetId);
            ps.setBigDecimal(3, delta);
            int rows = ps.executeUpdate();
            if (rows == 1) {
                return 1;
            }
            if (rows == 0) {
                Budget existing = findById(conn, SELECT_BY_ID_FOR_UPDATE, budgetId);
                if (existing == null) {
                    throw new DataAccessException(
                            "Cannot adjust spent amount: budget " + budgetId + " does not exist", null);
                }
                throw new DataAccessException(
                        "Insufficient spent_amount in budget " + budgetId
                                + " (current=" + existing.getSpentAmount()
                                + ", delta=" + delta + "): resulting total cannot be negative",
                        null);
            }
            throw new DataAccessException(
                    "Unexpected row count (" + rows + ") updating budget " + budgetId, null);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update spent amount for budget " + budgetId, e);
        }
    }

    @Override
    public List<Budget> findAll() {
        List<Budget> list = new ArrayList<>();
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list budgets", e);
        }
    }

    @Override
    public void update(Budget budget) {
        if (budget == null) {
            throw new IllegalArgumentException("Budget is required");
        }
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPDATE)) {
            ps.setString(1, budget.getCategory());
            ps.setString(2, budget.getMonth());
            ps.setBigDecimal(3, budget.getLimitAmount());
            ps.setBigDecimal(4, budget.getSpentAmount());
            ps.setInt(5, budget.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update budget " + budget.getId(), e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped limit update; preserves {@code spent_amount}.
     */
    public int updateLimitByIdAndUserId(Connection conn, int budgetId, int userId, BigDecimal newLimit) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        BigDecimal validatedLimit = Budget.requireLimit(newLimit);
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_LIMIT_BY_ID_AND_USER)) {
            ps.setBigDecimal(1, validatedLimit);
            ps.setInt(2, budgetId);
            ps.setInt(3, userId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to update limit for budget " + budgetId + " and user " + userId, e);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete budget " + id, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped budget deletion.
     */
    public int deleteByIdAndUserId(Connection conn, int budgetId, int userId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(DELETE_BY_ID_AND_USER)) {
            ps.setInt(1, budgetId);
            ps.setInt(2, userId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to delete budget " + budgetId + " for user " + userId, e);
        }
    }

    private Budget mapRow(ResultSet rs) throws SQLException {
        Budget b = new Budget(
                rs.getInt("id"),
                rs.getInt("user_id"),
                rs.getString("category"),
                rs.getString("month"),
                rs.getBigDecimal("limit_amount"));
        b.setSpentAmount(rs.getBigDecimal("spent_amount"));
        return b;
    }
}
