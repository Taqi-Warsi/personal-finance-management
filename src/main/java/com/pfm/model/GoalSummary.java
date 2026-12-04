package com.pfm.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable aggregate summary of a user's financial goals.
 *
 * <p>Totals reflect each goal's cumulative {@code saved_amount} stored in the {@code goals} table,
 * not contributions filtered to a report date range.
 */
public final class GoalSummary {

    private final int totalGoals;
    private final int activeGoals;
    private final int completedGoals;
    private final BigDecimal totalTargetAmount;
    private final BigDecimal totalSavedAmount;
    private final BigDecimal totalRemainingAmount;
    private final BigDecimal overallProgressPercent;

    public GoalSummary(
            int totalGoals,
            int activeGoals,
            int completedGoals,
            BigDecimal totalTargetAmount,
            BigDecimal totalSavedAmount,
            BigDecimal totalRemainingAmount,
            BigDecimal overallProgressPercent
    ) {
        if (totalGoals < 0 || activeGoals < 0 || completedGoals < 0) {
            throw new IllegalArgumentException("Goal counts cannot be negative");
        }
        this.totalGoals = totalGoals;
        this.activeGoals = activeGoals;
        this.completedGoals = completedGoals;
        this.totalTargetAmount = Objects.requireNonNull(totalTargetAmount, "totalTargetAmount must not be null")
                .setScale(2, RoundingMode.HALF_UP);
        this.totalSavedAmount = Objects.requireNonNull(totalSavedAmount, "totalSavedAmount must not be null")
                .setScale(2, RoundingMode.HALF_UP);
        this.totalRemainingAmount = Objects.requireNonNull(totalRemainingAmount, "totalRemainingAmount must not be null")
                .setScale(2, RoundingMode.HALF_UP);
        this.overallProgressPercent = Objects.requireNonNull(overallProgressPercent, "overallProgressPercent must not be null")
                .setScale(2, RoundingMode.HALF_UP);
    }

    public int getTotalGoals() {
        return totalGoals;
    }

    public int getActiveGoals() {
        return activeGoals;
    }

    public int getCompletedGoals() {
        return completedGoals;
    }

    public BigDecimal getTotalTargetAmount() {
        return totalTargetAmount;
    }

    public BigDecimal getTotalSavedAmount() {
        return totalSavedAmount;
    }

    public BigDecimal getTotalRemainingAmount() {
        return totalRemainingAmount;
    }

    public BigDecimal getOverallProgressPercent() {
        return overallProgressPercent;
    }
}
