package com.pfm.dao;

import com.pfm.exception.DataAccessException;
import com.pfm.model.Goal;
import com.pfm.model.GoalStatus;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class GoalDao implements Dao<Goal> {

    private static final String INSERT =
            "INSERT INTO goals (user_id, goal_name, description, target_amount, saved_amount, deadline, status) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)";
    private static final String SELECT_BY_ID_AND_USER = "SELECT * FROM goals WHERE id = ? AND user_id = ?";
    private static final String SELECT_BY_ID_AND_USER_FOR_UPDATE = SELECT_BY_ID_AND_USER + " FOR UPDATE";
    private static final String SELECT_BY_USER =
            "SELECT * FROM goals WHERE user_id = ? ORDER BY created_at DESC, id DESC";
    private static final String UPDATE_DETAILS_BY_ID_AND_USER =
            "UPDATE goals SET goal_name = ?, description = ?, target_amount = ?, deadline = ?, "
                    + "status = CASE WHEN saved_amount = ? THEN 'COMPLETED' ELSE 'ACTIVE' END "
                    + "WHERE id = ? AND user_id = ? AND saved_amount <= ?";
    private static final String ADD_SAVINGS_BY_ID_AND_USER =
            "UPDATE goals "
                    + "SET status = CASE WHEN saved_amount + ? = target_amount THEN 'COMPLETED' ELSE 'ACTIVE' END, "
                    + "saved_amount = saved_amount + ? "
                    + "WHERE id = ? AND user_id = ? AND status = 'ACTIVE' AND saved_amount + ? <= target_amount";

    @Override
    public void save(Goal goal) {
        if (goal == null) {
            throw new IllegalArgumentException("Goal is required");
        }
        try (Connection conn = DBConnectionUtil.getConnection()) {
            save(conn, goal);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save goal", e);
        }
    }

    /**
     * Transaction-aware insert using a caller-supplied connection.
     */
    public void save(Connection conn, Goal goal) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (goal == null) {
            throw new IllegalArgumentException("Goal is required");
        }
        if (goal.getGoalName() == null || goal.getGoalName().isBlank()) {
            throw new IllegalArgumentException("Goal name is required");
        }
        if (goal.getTargetAmount() == null) {
            throw new IllegalArgumentException("Target amount is required");
        }
        if (goal.getSavedAmount() == null) {
            throw new IllegalArgumentException("Saved amount is required");
        }
        if (goal.getStatus() == null) {
            throw new IllegalArgumentException("Goal status is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, goal.getUserId());
            ps.setString(2, goal.getGoalName());
            ps.setString(3, goal.getDescription());
            ps.setBigDecimal(4, goal.getTargetAmount());
            ps.setBigDecimal(5, goal.getSavedAmount());
            ps.setDate(6, goal.getDeadline() != null ? Date.valueOf(goal.getDeadline()) : null);
            ps.setString(7, goal.getStatus().name());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    goal.setId(keys.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save goal", e);
        }
    }

    /**
     * Unscoped lookup is disabled to enforce ownership checks; use
     * {@link #findByIdAndUserId(int, int)} or {@code GoalService.getGoalById(...)}.
     */
    @Override
    public Goal findById(int id) {
        throw new UnsupportedOperationException(
                "Unscoped findById is disabled on GoalDao; use findByIdAndUserId(goalId, userId)");
    }

    public Goal findByIdAndUserId(int goalId, int userId) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findByIdAndUserId(conn, goalId, userId);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find goal " + goalId + " for user " + userId, e);
        }
    }

    public Goal findByIdAndUserId(Connection conn, int goalId, int userId) {
        return findByIdAndUser(conn, SELECT_BY_ID_AND_USER, goalId, userId);
    }

    /**
     * Transaction-aware, ownership-scoped lookup acquiring a row lock ({@code FOR UPDATE}).
     */
    public Goal findByIdAndUserIdForUpdate(Connection conn, int goalId, int userId) {
        return findByIdAndUser(conn, SELECT_BY_ID_AND_USER_FOR_UPDATE, goalId, userId);
    }

    public List<Goal> findByUserId(int userId) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findByUserId(conn, userId);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list goals for user " + userId, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped lookup of all goals belonging to {@code userId}.
     */
    public List<Goal> findByUserId(Connection conn, int userId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        List<Goal> goals = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_USER)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    goals.add(mapRow(rs));
                }
            }
            return goals;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list goals for user " + userId, e);
        }
    }

    /**
     * Unscoped listing is disabled to enforce ownership checks; use
     * {@link #findByUserId(int)} or {@code GoalService.getGoalsByUser(...)}.
     */
    @Override
    public List<Goal> findAll() {
        throw new UnsupportedOperationException(
                "Unscoped findAll is disabled on GoalDao; use findByUserId(userId)");
    }

    /**
     * Unscoped update is disabled to enforce ownership, locking, and state invariants; use
     * {@code GoalService.updateGoal(...)} or {@code GoalService.addSavings(...)}.
     */
    @Override
    public void update(Goal goal) {
        throw new UnsupportedOperationException(
                "Unscoped update is disabled on GoalDao; use updateDetails or addSavings");
    }

    /**
     * Transaction-aware, ownership-scoped update of editable goal details.
     * Recomputes {@code status} in SQL so completed goals become {@code ACTIVE} when target increases.
     */
    public int updateDetails(
            Connection conn,
            int goalId,
            int userId,
            String goalName,
            String description,
            BigDecimal targetAmount,
            LocalDate deadline
    ) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (goalName == null || goalName.isBlank()) {
            throw new IllegalArgumentException("Goal name is required");
        }
        if (targetAmount == null) {
            throw new IllegalArgumentException("Target amount is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_DETAILS_BY_ID_AND_USER)) {
            ps.setString(1, goalName);
            ps.setString(2, description);
            ps.setBigDecimal(3, targetAmount);
            ps.setDate(4, deadline != null ? Date.valueOf(deadline) : null);
            ps.setBigDecimal(5, targetAmount);
            ps.setInt(6, goalId);
            ps.setInt(7, userId);
            ps.setBigDecimal(8, targetAmount);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update goal " + goalId + " for user " + userId, e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped atomic savings contribution.
     * Enforces {@code status = 'ACTIVE'} and {@code saved_amount + contribution <= target_amount},
     * and computes the resulting {@code status} directly in SQL.
     */
    public int addSavings(
            Connection conn,
            int goalId,
            int userId,
            BigDecimal contribution
    ) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (contribution == null) {
            throw new IllegalArgumentException("Savings contribution is required");
        }
        if (contribution.signum() <= 0) {
            throw new IllegalArgumentException("Savings contribution must be positive");
        }
        try (PreparedStatement ps = conn.prepareStatement(ADD_SAVINGS_BY_ID_AND_USER)) {
            ps.setBigDecimal(1, contribution);
            ps.setBigDecimal(2, contribution);
            ps.setInt(3, goalId);
            ps.setInt(4, userId);
            ps.setBigDecimal(5, contribution);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to add savings to goal " + goalId + " for user " + userId, e);
        }
    }

    /**
     * Unscoped deletion is disabled to enforce ownership checks.
     */
    @Override
    public void delete(int id) {
        throw new UnsupportedOperationException(
                "Unscoped delete is disabled on GoalDao; ownership verification is required");
    }

    private Goal findByIdAndUser(Connection conn, String sql, int goalId, int userId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, goalId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find goal " + goalId + " for user " + userId, e);
        }
    }

    private Goal mapRow(ResultSet rs) throws SQLException {
        Date deadlineSql = rs.getDate("deadline");
        LocalDate deadline = deadlineSql != null ? deadlineSql.toLocalDate() : null;

        Goal goal = new Goal(
                rs.getInt("id"),
                rs.getInt("user_id"),
                rs.getString("goal_name"),
                rs.getString("description"),
                rs.getBigDecimal("target_amount"),
                deadline);

        goal.setSavedAmount(rs.getBigDecimal("saved_amount"));
        goal.setStatus(GoalStatus.valueOf(rs.getString("status")));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            goal.setCreatedAt(created.toLocalDateTime());
        }
        Timestamp updated = rs.getTimestamp("updated_at");
        if (updated != null) {
            goal.setUpdatedAt(updated.toLocalDateTime());
        }
        return goal;
    }
}
