package com.pfm.model;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;

public class Feedback {

    public static final int MAX_MESSAGE_LENGTH = 2000;
    public static final Set<String> ALLOWED_STATUSES = Set.of("OPEN", "IN_PROGRESS", "RESOLVED");

    private int id;
    private int userId;
    private String message;
    private String status;          // OPEN, IN_PROGRESS, RESOLVED
    private LocalDateTime createdAt;

    public Feedback(int id, int userId, String message) {
        this.id = id;
        this.userId = userId;
        this.message = requireValidMessage(message);
        this.status = "OPEN";
        this.createdAt = LocalDateTime.now();
    }

    public static String requireValidMessage(String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Feedback message is required");
        }
        String trimmed = message.trim();
        if (trimmed.length() > MAX_MESSAGE_LENGTH) {
            throw new IllegalArgumentException(
                    "Feedback message cannot exceed " + MAX_MESSAGE_LENGTH + " characters");
        }
        return trimmed;
    }

    public static String requireValidStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("Feedback status is required");
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException(
                    "Unsupported feedback status: " + status
                            + " (allowed: OPEN, IN_PROGRESS, RESOLVED)");
        }
        return normalized;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = requireValidMessage(message); }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = requireValidStatus(status); }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override
    public String toString() {
        return "Feedback [user=" + userId + ", status=" + status + ", " + message + "]";
    }
}