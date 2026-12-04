package com.pfm.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public class Expense {

    public static final int MAX_CATEGORY_LENGTH = 50;
    public static final int MAX_NOTE_LENGTH = 255;
    public static final BigDecimal MAX_MONETARY_AMOUNT = new BigDecimal("99999999.99");

    private int id;
    private int userId;
    private String category;
    private BigDecimal amount;
    private LocalDate expenseDate;
    private String note;

    public Expense(int id, int userId, String category, BigDecimal amount,
                   LocalDate expenseDate, String note) {
        this.id = id;
        this.userId = userId;
        this.category = category;
        this.amount = amount;
        this.expenseDate = expenseDate;
        this.note = note;
    }

    /**
     * Validates and normalizes all mutable fields against database schema constraints.
     */
    public void validate() {
        this.category = requireCategory(category);
        this.amount = requireAmount(amount);
        this.expenseDate = requireExpenseDate(expenseDate);
        this.note = normalizeNote(note);
    }

    public static String requireCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Expense category is required");
        }
        String trimmed = category.trim();
        if (trimmed.length() > MAX_CATEGORY_LENGTH) {
            throw new IllegalArgumentException(
                    "Expense category cannot exceed " + MAX_CATEGORY_LENGTH + " characters");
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

    public static BigDecimal requireAmount(BigDecimal amount) {
        BigDecimal scaled = requireExactScale2(amount, "Expense amount");
        if (scaled.signum() <= 0) {
            throw new IllegalArgumentException("Expense amount must be positive");
        }
        return scaled;
    }

    public static LocalDate requireExpenseDate(LocalDate expenseDate) {
        if (expenseDate == null) {
            throw new IllegalArgumentException("Expense date is required");
        }
        int year = expenseDate.getYear();
        if (year < 1000 || year > 9999) {
            throw new IllegalArgumentException("Expense date year must be a 4-digit year (1000-9999)");
        }
        return expenseDate;
    }

    public static String normalizeNote(String note) {
        if (note == null) {
            return null;
        }
        String trimmed = note.trim();
        if (trimmed.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException(
                    "Expense note cannot exceed " + MAX_NOTE_LENGTH + " characters");
        }
        return trimmed;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = requireCategory(category); }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = requireAmount(amount); }

    public LocalDate getExpenseDate() { return expenseDate; }
    public void setExpenseDate(LocalDate expenseDate) { this.expenseDate = requireExpenseDate(expenseDate); }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = normalizeNote(note); }

    @Override
    public String toString() {
        return "Expense [" + category + ", " + amount + ", " + expenseDate + "]";
    }
}