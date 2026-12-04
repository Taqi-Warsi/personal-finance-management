package com.pfm.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable summary of a single monthly category budget within a financial report.
 */
public final class BudgetReportItem {

    private final String category;
    private final String month;
    private final BigDecimal limitAmount;
    private final BigDecimal spentAmount;
    private final BigDecimal remainingAmount;
    private final BigDecimal usagePercent;
    private final boolean exceeded;

    public BudgetReportItem(
            String category,
            String month,
            BigDecimal limitAmount,
            BigDecimal spentAmount,
            BigDecimal remainingAmount,
            BigDecimal usagePercent
    ) {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Budget category is required");
        }
        this.category = category.trim();
        this.month = month;
        this.limitAmount = Objects.requireNonNull(limitAmount, "limitAmount must not be null")
                .setScale(2, RoundingMode.HALF_UP);
        this.spentAmount = Objects.requireNonNull(spentAmount, "spentAmount must not be null")
                .setScale(2, RoundingMode.HALF_UP);
        this.remainingAmount = Objects.requireNonNull(remainingAmount, "remainingAmount must not be null")
                .setScale(2, RoundingMode.HALF_UP);
        this.usagePercent = Objects.requireNonNull(usagePercent, "usagePercent must not be null")
                .setScale(2, RoundingMode.HALF_UP);
        this.exceeded = this.spentAmount.compareTo(this.limitAmount) > 0;
    }

    public String getCategory() {
        return category;
    }

    public String getMonth() {
        return month;
    }

    public BigDecimal getLimitAmount() {
        return limitAmount;
    }

    public BigDecimal getSpentAmount() {
        return spentAmount;
    }

    public BigDecimal getRemainingAmount() {
        return remainingAmount;
    }

    public BigDecimal getUsagePercent() {
        return usagePercent;
    }

    public boolean isExceeded() {
        return exceeded;
    }
}
