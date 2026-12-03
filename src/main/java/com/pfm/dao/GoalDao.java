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
    private static final String SELECT_BY_ID = "SELECT * FROM goals WHERE id = ?";
    private static final String SELECT_BY_ID_AND_USER = "SELECT * FROM goals WHERE id = ? AND user_id = ?";
    private static final String SELECT_BY_ID_AND_USER_FOR_UPDATE = SELECT_BY_ID_AND_USER + " FOR UPDATE";
    private static final String SELECT_BY_USER =
            "SELECT * FROM goals WHERE user_id = ? ORDER BY created_at DESC, id DESC";
    private static final String SELECT_ALL = "SELECT * FROM goals";
    private static final String UPDATE =
            "UPDATE goals SET goal_name = ?, description = ?, target_amount = ?, saved_amount = ?, "
                    + "deadline = ?, status = ? WHERE id = ?";
    private static final String UPDATE_DETAILS_BY_ID_AND_USER =
            "UPDATE goals SET goal_name = ?, description = ?, target_amount = ?, deadline = ?, "
                    + "status = CASE WHEN saved_amount = ? THEN 'COMPLETED' ELSE 'ACTIVE' END "
                    + "WHERE id = ? AND user_id = ? AND saved_amount <= ?";
    private static final String ADD_SAVINGS_BY_ID_AND_USER =
            "UPDATE goals SET saved_amount = saved_amount + ?, status = ? "
                    + "WHERE id = ? AND user_id = ? AND status = 'ACTIVE' AND saved_amount + ? <= target_amount";
    private static final String DELETE = "DELETE FROM goals WHERE id = ?";

    @Override
    public void save(Goal goal) {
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
     * Preserved for {@link Dao} interface compatibility only.
     * Application workflows must call {@code GoalService.getGoalById(...)}
     * so ownership and authorization checks are enforced.
     */
    @Override
    public Goal findById(int id) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findSingle(conn, SELECT_BY_ID, id, "Failed to find goal " + id);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find goal " + id, e);
        }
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
        List<Goal> goals = new ArrayList<>();
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_USER)) {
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
     * Preserved for {@link Dao} interface compatibility only.
     * Application workflows must call {@code GoalService.getGoalsByUser(...)}
     * so results remain scoped to the authenticated owner.
     */
    @Override
    public List<Goal> findAll() {
        List<Goal> goals = new ArrayList<>();
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                goals.add(mapRow(rs));
            }
            return goals;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list goals", e);
        }
    }

    /**
     * Preserved for {@link Dao} interface compatibility only.
     * Application workflows must call {@code GoalService.updateGoal(...)} or
     * {@code GoalService.addSavings(...)} so ownership, locking, and business invariants are enforced.
     */
    @Override
    public void update(Goal goal) {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPDATE)) {
            ps.setString(1, goal.getGoalName());
            ps.setString(2, goal.getDescription());
            ps.setBigDecimal(3, goal.getTargetAmount());
            ps.setBigDecimal(4, goal.getSavedAmount());
            ps.setDate(5, goal.getDeadline() != null ? Date.valueOf(goal.getDeadline()) : null);
            ps.setString(6, goal.getStatus().name());
            ps.setInt(7, goal.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update goal " + goal.getId(), e);
        }
    }

    /**
     * Transaction-aware, ownership-scoped update of editable goal details.
     * Recomputes {@code status} so completed goals become {@code ACTIVE} when target increases.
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
     * Enforces {@code status = 'ACTIVE'} and {@code saved_amount + contribution <= target_amount}.
     */
    public int addSavings(
            Connection conn,
            int goalId,
            int userId,
            BigDecimal contribution,
            GoalStatus nextStatus
    ) {
        try (PreparedStatement ps = conn.prepareStatement(ADD_SAVINGS_BY_ID_AND_USER)) {
            ps.setBigDecimal(1, contribution);
            ps.setString(2, nextStatus.name());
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
     * Preserved for {@link Dao} interface compatibility only.
     * Does not scope deletion by {@code user_id}; application workflows must enforce ownership.
     */
    @Override
    public void delete(int id) {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete goal " + id, e);
        }
    }

    private Goal findSingle(Connection conn, String sql, int id, String errorMsg) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException(errorMsg, e);
        }
    }

    private Goal findByIdAndUser(Connection conn, String sql, int goalId, int userId) {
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
