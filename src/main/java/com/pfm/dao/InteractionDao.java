package com.pfm.dao;

import com.pfm.exception.DataAccessException;
import com.pfm.model.Interaction;
import com.pfm.util.DBConnectionUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class InteractionDao implements Dao<Interaction> {

    private static final String INSERT =
            "INSERT INTO interactions (advisor_id, user_id, message) VALUES (?, ?, ?)";
    private static final String SELECT_BY_ID = "SELECT * FROM interactions WHERE id = ?";
    private static final String SELECT_BY_ID_AND_ADVISOR =
            "SELECT * FROM interactions WHERE id = ? AND advisor_id = ?";
    private static final String SELECT_BY_USER =
            "SELECT * FROM interactions WHERE user_id = ? ORDER BY timestamp ASC, id ASC";
    private static final String SELECT_BY_ADVISOR =
            "SELECT * FROM interactions WHERE advisor_id = ? ORDER BY timestamp ASC, id ASC";
    private static final String SELECT_BY_ADVISOR_AND_USER =
            "SELECT * FROM interactions WHERE advisor_id = ? AND user_id = ? ORDER BY timestamp ASC, id ASC";
    private static final String SELECT_ALL = "SELECT * FROM interactions";
    private static final String UPDATE = "UPDATE interactions SET message = ? WHERE id = ?";
    private static final String DELETE = "DELETE FROM interactions WHERE id = ?";

    @Override
    public void save(Interaction interaction) {
        if (interaction == null) {
            throw new IllegalArgumentException("Interaction is required");
        }
        try (Connection conn = DBConnectionUtil.getConnection()) {
            save(conn, interaction);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save interaction", e);
        }
    }

    /**
     * Transaction-aware insert using a caller-supplied connection.
     */
    public void save(Connection conn, Interaction interaction) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        if (interaction == null) {
            throw new IllegalArgumentException("Interaction is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, interaction.getAdvisorId());
            ps.setInt(2, interaction.getUserId());
            ps.setString(3, interaction.getMessage());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    interaction.setId(keys.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save interaction", e);
        }
    }

    @Override
    public Interaction findById(int id) {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find interaction " + id, e);
        }
    }

    public Interaction findByIdAndAdvisorId(Connection conn, int interactionId, int advisorId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID_AND_ADVISOR)) {
            ps.setInt(1, interactionId);
            ps.setInt(2, advisorId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to find interaction " + interactionId + " for advisor " + advisorId, e);
        }
    }

    public List<Interaction> findByUserId(int userId) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findByUserId(conn, userId);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list interactions for user " + userId, e);
        }
    }

    public List<Interaction> findByUserId(Connection conn, int userId) {
        return queryList(conn, SELECT_BY_USER, userId, "Failed to list interactions for user " + userId);
    }

    public List<Interaction> findByAdvisorId(int advisorId) {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return findByAdvisorId(conn, advisorId);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list interactions for advisor " + advisorId, e);
        }
    }

    public List<Interaction> findByAdvisorId(Connection conn, int advisorId) {
        return queryList(conn, SELECT_BY_ADVISOR, advisorId, "Failed to list interactions for advisor " + advisorId);
    }

    /**
     * Transaction-aware chronological history between a specific advisor and user.
     */
    public List<Interaction> findByAdvisorAndUser(Connection conn, int advisorId, int userId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        List<Interaction> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_ADVISOR_AND_USER)) {
            ps.setInt(1, advisorId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Failed to list interactions between advisor " + advisorId + " and user " + userId, e);
        }
    }

    @Override
    public List<Interaction> findAll() {
        List<Interaction> list = new ArrayList<>();
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list interactions", e);
        }
    }

    @Override
    public void update(Interaction interaction) {
        if (interaction == null) {
            throw new IllegalArgumentException("Interaction is required");
        }
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPDATE)) {
            ps.setString(1, interaction.getMessage());
            ps.setInt(2, interaction.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update interaction " + interaction.getId(), e);
        }
    }

    @Override
    public void delete(int id) {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete interaction " + id, e);
        }
    }

    private List<Interaction> queryList(Connection conn, String sql, int param, String errorMessage) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection is required");
        }
        List<Interaction> list = new ArrayList<>();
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

    private Interaction mapRow(ResultSet rs) throws SQLException {
        Interaction i = new Interaction(rs.getInt("id"), rs.getInt("advisor_id"),
                rs.getInt("user_id"), rs.getString("message"));
        Timestamp ts = rs.getTimestamp("timestamp");
        if (ts != null) {
            i.setTimestamp(ts.toLocalDateTime());
        }
        return i;
    }
}