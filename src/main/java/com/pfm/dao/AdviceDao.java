package com.pfm.dao;

import com.pfm.exception.DataAccessException;
import com.pfm.model.Advice;
import com.pfm.util.DBConnectionUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AdviceDao implements Dao<Advice> {

    private static final String INSERT =
            "INSERT INTO advice (advisor_id, user_id, message) VALUES (?, ?, ?)";
    private static final String SELECT_BY_ID = "SELECT * FROM advice WHERE id = ?";
    private static final String SELECT_BY_ID_AND_USER =
            "SELECT * FROM advice WHERE id = ? AND user_id = ?";
    private static final String SELECT_BY_ID_AND_ADVISOR =
            "SELECT * FROM advice WHERE id = ? AND advisor_id = ?";
    private static final String SELECT_BY_USER =
            "SELECT * FROM advice WHERE user_id = ? ORDER BY created_at DESC, id DESC";
    private static final String SELECT_BY_ADVISOR =
            "SELECT * FROM advice WHERE advisor_id = ? ORDER BY created_at DESC, id DESC";
    private static final String SELECT_ALL = "SELECT * FROM advice";
    private static final String UPDATE = "UPDATE advice SET message = ? WHERE id = ?";
    private static final String UPDATE_BY_ID_AND_ADVISOR =
            "UPDATE advice SET message = ? WHERE id = ? AND advisor_id = ?";
    private static final String DELETE = "DELETE FROM advice WHERE id = ?";
    private static final String DELETE_BY_ID_AND_ADVISOR =
            "DELETE FROM advice WHERE id = ? AND advisor_id = ?";

    @Override
    public void save(Advice advice) {
        if (advice == null) {
            throw new IllegalArgumentException("Advice is required");
        }
        try (Connection conn = DBConnectionUtil.getConnection()) {
            save(conn, advice);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save advice", e);
        }
    }

    /**
     * Transaction-aware insert using a caller-supplied connection.
     */
    public void save(Connection conn, Advice advice) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (advice == null) {
            throw new IllegalArgumentException("Advice is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, advice.getAdvisorId());
            ps.setInt(2, advice.getUserId());
            ps.setString(3, advice.getMessage());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    advice.setId(keys.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save advice", e);
        }
    }

    @Override
    public Advice findById(int id) {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find advice " + id, e);
        }
    }

    public Advice findByIdAndUserId(Connection conn, int adviceId, int userId) {
        return findByIdAndOwner(conn, SELECT_BY_ID_AND_USER, adviceId, userId,
                "Failed to find advice " + adviceId + " for user " + userId);
    }

    public Advice findByIdAndAdvisorId(Connection conn, int adviceId, int advisorId) {
        return findByIdAndOwner(conn, SELECT_BY_ID_AND_ADVISOR, adviceId, advisorId,
                "Failed to find advice " + adviceId + " for advisor " + advisorId);
    }

    public List<Advice> findByUserId(int userId) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findByUserId(conn, userId);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list advice for user " + userId, e);
        }
    }

    public List<Advice> findByUserId(Connection conn, int userId) {
        return queryList(conn, SELECT_BY_USER, userId, "Failed to list advice for user " + userId);
    }

    public List<Advice> findByAdvisorId(int advisorId) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findByAdvisorId(conn, advisorId);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list advice by advisor " + advisorId, e);
        }
    }

    public List<Advice> findByAdvisorId(Connection conn, int advisorId) {
        return queryList(conn, SELECT_BY_ADVISOR, advisorId, "Failed to list advice by advisor " + advisorId);
    }

    @Override
    public List<Advice> findAll() {
        List<Advice> list = new ArrayList<>();
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list advice", e);
        }
    }

    @Override
    public void update(Advice advice) {
        if (advice == null) {
            throw new IllegalArgumentException("Advice is required");
        }
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPDATE)) {
            ps.setString(1, advice.getMessage());
            ps.setInt(2, advice.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update advice " + advice.getId(), e);
        }
    }

    /**
     * Transaction-aware, advisor-scoped advice message update.
     */
    public int updateByIdAndAdvisorId(Connection conn, int adviceId, int advisorId, String message) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Advice message is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_BY_ID_AND_ADVISOR)) {
            ps.setString(1, message);
            ps.setInt(2, adviceId);
            ps.setInt(3, advisorId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to update advice " + adviceId + " for advisor " + advisorId, e);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete advice " + id, e);
        }
    }

    /**
     * Transaction-aware, advisor-scoped advice deletion.
     */
    public int deleteByIdAndAdvisorId(Connection conn, int adviceId, int advisorId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(DELETE_BY_ID_AND_ADVISOR)) {
            ps.setInt(1, adviceId);
            ps.setInt(2, advisorId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to delete advice " + adviceId + " for advisor " + advisorId, e);
        }
    }

    private Advice findByIdAndOwner(Connection conn, String sql, int adviceId, int ownerId, String errorMessage) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, adviceId);
            ps.setInt(2, ownerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException(errorMessage, e);
        }
    }

    private List<Advice> queryList(Connection conn, String sql, int param, String errorMessage) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        List<Advice> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException(errorMessage, e);
        }
    }

    private Advice mapRow(ResultSet rs) throws SQLException {
        Advice a = new Advice(rs.getInt("id"), rs.getInt("advisor_id"),
                rs.getInt("user_id"), rs.getString("message"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            a.setCreatedAt(ts.toLocalDateTime());
        }
        return a;
    }
}