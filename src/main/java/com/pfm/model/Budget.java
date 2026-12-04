package com.pfm.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

public class Budget {

    public static final int MAX_CATEGORY_LENGTH = 50;
    public static final BigDecimal MAX_MONETARY_AMOUNT = new BigDecimal("99999999.99");
    private static final Pattern MONTH_PATTERN = Pattern.compile("^\\d{4}-\\d{2}$");

    private int id;
    private int userId;
    private String category;
    private String month;              // format: "2026-10"
    private BigDecimal limitAmount;
    private BigDecimal spentAmount;

    // Throws IllegalArgumentException for invalid input. BudgetService turns that
    // into an InvalidBudgetException with a user-friendly message.
    public Budget(int id, int userId, String category, String month, BigDecimal limitAmount) {
        this.id = id;
        this.userId = userId;
        this.category = requireCategory(category);
        this.month = requireMonth(month);
        this.limitAmount = requireLimit(limitAmount);
        this.spentAmount = new BigDecimal("0.00");
    }

    public boolean isExceeded() {
        return spentAmount.compareTo(limitAmount) > 0;
    }

    public BigDecimal getRemainingAmount() {
        return limitAmount.subtract(spentAmount).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getUsagePercent() {
        if (limitAmount.signum() == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        }
        return spentAmount.multiply(BigDecimal.valueOf(100))
                .divide(limitAmount, 2, RoundingMode.HALF_UP);
    }

    public static String requireCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Budget category is required");
        }
        String trimmed = category.trim();
        if (trimmed.length() > MAX_CATEGORY_LENGTH) {
            throw new IllegalArgumentException(
                    "Budget category cannot exceed " + MAX_CATEGORY_LENGTH + " characters");
        }
        return trimmed;
    }

    public static String requireMonth(String month) {
        if (month == null || month.isBlank()) {
            throw new IllegalArgumentException("Budget month is required");
        }
        String trimmed = month.trim();
        if (!MONTH_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Budget month must look like 2026-10");
        }
        try {
            YearMonth.parse(trimmed);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Budget month must look like 2026-10");
        }
        return trimmed;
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
            throw new IllegalArgumentException(fieldName + " exceeds DECIMAL(10,2) maximum");
        }
        return scaled;
    }

    public static BigDecimal requireLimit(BigDecimal limit) {
        BigDecimal scaled = requireExactScale2(limit, "Budget limit");
        if (scaled.signum() <= 0) {
            throw new IllegalArgumentException("Budget limit must be a positive amount");
        }
        return scaled;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = requireCategory(category); }

    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = requireMonth(month); }

    public BigDecimal getLimitAmount() { return limitAmount; }
    public void setLimitAmount(BigDecimal limitAmount) { this.limitAmount = requireLimit(limitAmount); }

    public BigDecimal getSpentAmount() { return spentAmount; }

    public void setSpentAmount(BigDecimal spentAmount) {
        BigDecimal scaled = requireExactScale2(spentAmount, "Spent amount");
        if (scaled.signum() < 0) {
            throw new IllegalArgumentException("Spent amount cannot be negative");
        }
        this.spentAmount = scaled;
    }

    @Override
    public String toString() {
        return "Budget [" + category + ", " + month + ", spent " + spentAmount + "/" + limitAmount + "]";
    }
}
