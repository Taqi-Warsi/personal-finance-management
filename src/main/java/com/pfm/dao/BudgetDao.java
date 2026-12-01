package com.pfm.dao;

import com.pfm.exception.DataAccessException;
import com.pfm.model.Budget;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class BudgetDao implements Dao<Budget> {

    private static final String INSERT =
            "INSERT INTO budgets (user_id, category, month, limit_amount, spent_amount) VALUES (?, ?, ?, ?, ?)";
    private static final String SELECT_BY_ID = "SELECT * FROM budgets WHERE id = ?";
    private static final String SELECT_BY_USER = "SELECT * FROM budgets WHERE user_id = ?";
    private static final String SELECT_ALL = "SELECT * FROM budgets";
    private static final String SELECT_BY_KEY =
            "SELECT * FROM budgets WHERE user_id = ? AND category = ? AND month = ?";
    // FOR UPDATE locks the matching row until the transaction commits or rolls back,
    // so concurrent expense inserts for the same budget queue up instead of racing.
    private static final String SELECT_BY_KEY_FOR_UPDATE = SELECT_BY_KEY + " FOR UPDATE";
    private static final String UPDATE =
            "UPDATE budgets SET category = ?, month = ?, limit_amount = ?, spent_amount = ? WHERE id = ?";
    private static final String ADJUST_SPENT =
            "UPDATE budgets SET spent_amount = spent_amount + ? WHERE id = ?";
    private static final String DELETE = "DELETE FROM budgets WHERE id = ?";

    @Override
    public void save(Budget budget) {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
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
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find budget " + id, e);
        }
    }

    public List<Budget> findByUserId(int userId) {
        List<Budget> list = new ArrayList<>();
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
            throw new DataAccessException("Failed to list budgets for user " + userId, e);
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

    // Transaction-aware. The database does the arithmetic itself, so the new value is
    // always based on the latest stored total. A negative delta reduces spending
    // (used when an expense is edited or deleted).
    // Returns the number of rows changed: callers must treat anything other than 1 as a failure.
    public int adjustSpent(Connection conn, int budgetId, BigDecimal delta) {
        try (PreparedStatement ps = conn.prepareStatement(ADJUST_SPENT)) {
            ps.setBigDecimal(1, delta);
            ps.setInt(2, budgetId);
            return ps.executeUpdate();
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
