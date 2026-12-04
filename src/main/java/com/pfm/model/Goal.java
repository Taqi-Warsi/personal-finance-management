package com.pfm.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents a user's financial savings goal.
 */
public class Goal {

    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_DESCRIPTION_LENGTH = 255;
    public static final BigDecimal MAX_MONETARY_AMOUNT = new BigDecimal("9999999999.99");

    private int id;
    private int userId;
    private String goalName;
    private String description;
    private BigDecimal targetAmount;
    private BigDecimal savedAmount;
    private LocalDate deadline;
    private GoalStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Goal(int id, int userId, String goalName, String description,
                BigDecimal targetAmount, LocalDate deadline) {
        this.id = id;
        this.userId = userId;
        this.goalName = requireGoalName(goalName);
        this.description = normalizeDescription(description);
        this.targetAmount = requirePositiveMonetaryAmount(targetAmount, "Target amount");
        this.savedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        this.deadline = deadline;
        this.status = GoalStatus.ACTIVE;
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static BigDecimal requireExactScale2(BigDecimal amount, String fieldName) {
        if (amount == null) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        final BigDecimal scaled;
        try {
            scaled = amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(fieldName + " cannot have more than 2 decimal places");
        }
        if (scaled.compareTo(MAX_MONETARY_AMOUNT) > 0) {
            throw new IllegalArgumentException(fieldName + " exceeds DECIMAL(12,2) maximum");
        }
        return scaled;
    }

    public static BigDecimal requirePositiveMonetaryAmount(BigDecimal amount, String fieldName) {
        BigDecimal scaled = requireExactScale2(amount, fieldName);
        if (scaled.signum() <= 0) {
            throw new IllegalArgumentException(fieldName + " must be positive");
        }
        return scaled;
    }

    public static String requireGoalName(String goalName) {
        if (goalName == null || goalName.isBlank()) {
            throw new IllegalArgumentException("Goal name is required");
        }
        String trimmed = goalName.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Goal name cannot exceed " + MAX_NAME_LENGTH + " characters");
        }
        return trimmed;
    }

    public static String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String trimmed = description.trim();
        if (trimmed.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException(
                    "Goal description cannot exceed " + MAX_DESCRIPTION_LENGTH + " characters");
        }
        return trimmed;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getGoalName() { return goalName; }
    public void setGoalName(String goalName) { this.goalName = requireGoalName(goalName); }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = normalizeDescription(description); }

    public BigDecimal getTargetAmount() { return targetAmount; }

    public void setTargetAmount(BigDecimal targetAmount) {
        BigDecimal validated = requirePositiveMonetaryAmount(targetAmount, "Target amount");
        if (this.savedAmount != null && validated.compareTo(this.savedAmount) < 0) {
            throw new IllegalArgumentException("Target amount cannot be less than saved amount");
        }
        this.targetAmount = validated;
        syncStatusFromAmounts();
    }

    public BigDecimal getSavedAmount() { return savedAmount; }

    public void setSavedAmount(BigDecimal savedAmount) {
        BigDecimal validated = requireExactScale2(savedAmount, "Saved amount");
        if (validated.signum() < 0) {
            throw new IllegalArgumentException("Saved amount cannot be negative");
        }
        if (this.targetAmount != null && validated.compareTo(this.targetAmount) > 0) {
            throw new IllegalArgumentException("Saved amount cannot exceed target amount");
        }
        this.savedAmount = validated;
        syncStatusFromAmounts();
    }

    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }

    public GoalStatus getStatus() { return status; }

    public void setStatus(GoalStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Goal status is required");
        }
        if (this.targetAmount != null && this.savedAmount != null) {
            GoalStatus expected = expectedStatus(this.savedAmount, this.targetAmount);
            if (status != expected) {
                throw new IllegalStateException(
                        "Goal status " + status + " is inconsistent with saved amount "
                                + this.savedAmount + " and target amount " + this.targetAmount);
            }
        }
        this.status = status;
    }

    private void syncStatusFromAmounts() {
        if (this.targetAmount != null && this.savedAmount != null) {
            this.status = expectedStatus(this.savedAmount, this.targetAmount);
        }
    }

    private static GoalStatus expectedStatus(BigDecimal saved, BigDecimal target) {
        return saved.compareTo(target) == 0 ? GoalStatus.COMPLETED : GoalStatus.ACTIVE;
    }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public String toString() {
        return "Goal [id=" + id + ", name=" + goalName + ", saved=" + savedAmount
                + "/" + targetAmount + ", status=" + status + "]";
    }
}
