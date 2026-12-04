package com.pfm.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Immutable user-scoped financial report over an inclusive date range [{@code startDate}, {@code endDate}].
 *
 * <ul>
 *     <li>Expenses are filtered inclusively to [{@code startDate}, {@code endDate}].</li>
 *     <li>Budgets cover {@code YYYY-MM} months overlapping [{@code startDate}, {@code endDate}] without proration.</li>
 *     <li>Goal summary reflects cumulative {@code saved_amount} across the user's goals,
 *         not contributions made exclusively within [{@code startDate}, {@code endDate}].</li>
 * </ul>
 */
public final class FinancialReport {

    private final int userId;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final BigDecimal totalExpenses;
    private final Map<YearMonth, BigDecimal> monthlyExpenses;
    private final Map<String, BigDecimal> expensesByCategory;
    private final String topExpenseCategory;
    private final List<BudgetReportItem> budgetSummaries;
    private final GoalSummary goalSummary;

    public FinancialReport(
            int userId,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal totalExpenses,
            Map<YearMonth, BigDecimal> monthlyExpenses,
            Map<String, BigDecimal> expensesByCategory,
            String topExpenseCategory,
            List<BudgetReportItem> budgetSummaries,
            GoalSummary goalSummary
    ) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        this.userId = userId;
        this.startDate = Objects.requireNonNull(startDate, "startDate must not be null");
        this.endDate = Objects.requireNonNull(endDate, "endDate must not be null");
        if (this.startDate.isAfter(this.endDate)) {
            throw new IllegalArgumentException("startDate cannot be after endDate");
        }
        this.totalExpenses = Objects.requireNonNull(totalExpenses, "totalExpenses must not be null")
                .setScale(2, RoundingMode.HALF_UP);

        Map<YearMonth, BigDecimal> monthlyCopy = new TreeMap<>();
        if (monthlyExpenses != null) {
            monthlyExpenses.forEach((k, v) -> {
                if (k != null && v != null) {
                    monthlyCopy.put(k, v.setScale(2, RoundingMode.HALF_UP));
                }
            });
        }
        this.monthlyExpenses = Collections.unmodifiableMap(monthlyCopy);

        Map<String, BigDecimal> categoryCopy = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (expensesByCategory != null) {
            expensesByCategory.forEach((k, v) -> {
                if (k != null && !k.isBlank() && v != null) {
                    categoryCopy.merge(k.trim(), v.setScale(2, RoundingMode.HALF_UP), BigDecimal::add);
                }
            });
        }
        this.expensesByCategory = Collections.unmodifiableMap(categoryCopy);

        this.topExpenseCategory = topExpenseCategory;
        this.budgetSummaries = budgetSummaries == null ? List.of() : List.copyOf(budgetSummaries);
        this.goalSummary = Objects.requireNonNull(goalSummary, "goalSummary must not be null");
    }

    public int getUserId() {
        return userId;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public BigDecimal getTotalExpenses() {
        return totalExpenses;
    }

    public Map<YearMonth, BigDecimal> getMonthlyExpenses() {
        return monthlyExpenses;
    }

    public Map<String, BigDecimal> getExpensesByCategory() {
        return expensesByCategory;
    }

    public String getTopExpenseCategory() {
        return topExpenseCategory;
    }

    public List<BudgetReportItem> getBudgetSummaries() {
        return budgetSummaries;
    }

    public GoalSummary getGoalSummary() {
        return goalSummary;
    }
}
