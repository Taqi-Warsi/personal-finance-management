package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.GoalDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.InsufficientDataException;
import com.pfm.model.AppUser;
import com.pfm.model.Budget;
import com.pfm.model.BudgetReportItem;
import com.pfm.model.Expense;
import com.pfm.model.FinancialReport;
import com.pfm.model.Goal;
import com.pfm.model.GoalStatus;
import com.pfm.model.GoalSummary;
import com.pfm.util.DBConnectionUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Generates user-scoped financial reports and category/budget analytics.
 */
public class ReportService {

    private static final String PERMISSION_VIEW_REPORTS = "VIEW_REPORTS";
    private static final BigDecimal ZERO_SCALED = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ExpenseDao expenseDao;
    private final BudgetDao budgetDao;
    private final GoalDao goalDao;

    public ReportService() {
        this(new ExpenseDao(), new BudgetDao(), new GoalDao());
    }

    public ReportService(ExpenseDao expenseDao, BudgetDao budgetDao, GoalDao goalDao) {
        this.expenseDao = Objects.requireNonNull(expenseDao, "expenseDao must not be null");
        this.budgetDao = Objects.requireNonNull(budgetDao, "budgetDao must not be null");
        this.goalDao = Objects.requireNonNull(goalDao, "goalDao must not be null");
    }

    /**
     * Generates an immutable, user-scoped financial report for the inclusive date range
     * [{@code startDate}, {@code endDate}] inside a single read-only JDBC transaction.
     *
     * <p>Expenses are filtered to [{@code startDate}, {@code endDate}], budgets cover overlapping
     * {@code YYYY-MM} months without proration, and goal totals reflect cumulative {@code saved_amount}.
     */
    public FinancialReport generateUserReport(AppUser actor, LocalDate startDate, LocalDate endDate) {
        AccessControl.require(actor, PERMISSION_VIEW_REPORTS);
        int userId = actor.getId();
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date");
        }

        String startMonth = YearMonth.from(startDate).toString();
        String endMonth = YearMonth.from(endDate).toString();

        return executeReadOnlyTransaction("user " + userId, conn -> {
            List<Expense> expenses = expenseDao.findByUserIdAndDateRange(conn, userId, startDate, endDate);
            List<Budget> budgets = budgetDao.findByUserIdAndMonthRange(conn, userId, startMonth, endMonth);
            List<Goal> goals = goalDao.findByUserId(conn, userId);
            return buildUserReport(userId, startDate, endDate, expenses, budgets, goals);
        });
    }

    /**
     * Convenience overload generating a report for the full calendar {@link YearMonth}.
     */
    public FinancialReport generateUserReport(AppUser actor, YearMonth month) {
        if (month == null) {
            throw new IllegalArgumentException("Report month is required");
        }
        return generateUserReport(actor, month.atDay(1), month.atEndOfMonth());
    }

    FinancialReport buildUserReport(
            int userId,
            LocalDate startDate,
            LocalDate endDate,
            List<Expense> expenses,
            List<Budget> budgets,
            List<Goal> goals
    ) {
        BigDecimal totalExpenses = ZERO_SCALED;
        Map<YearMonth, BigDecimal> monthlyTotals = new TreeMap<>();
        if (expenses != null) {
            for (Expense expense : expenses) {
                if (expense == null) {
                    continue;
                }
                BigDecimal amount = safeAmount(expense.getAmount());
                totalExpenses = totalExpenses.add(amount);
                if (expense.getExpenseDate() != null) {
                    YearMonth ym = YearMonth.from(expense.getExpenseDate());
                    monthlyTotals.merge(ym, amount, BigDecimal::add);
                }
            }
        }

        Map<YearMonth, BigDecimal> scaledMonthly = new TreeMap<>();
        monthlyTotals.forEach((ym, sum) -> scaledMonthly.put(ym, sum.setScale(2, RoundingMode.HALF_UP)));

        Map<String, BigDecimal> categoryTotals = totalByCategory(expenses);
        String topCategory = categoryTotals.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        List<BudgetReportItem> budgetItems = buildBudgetSummaries(budgets);
        GoalSummary goalSummary = buildGoalSummary(goals);

        return new FinancialReport(
                userId,
                startDate,
                endDate,
                totalExpenses.setScale(2, RoundingMode.HALF_UP),
                scaledMonthly,
                categoryTotals,
                topCategory,
                budgetItems,
                goalSummary);
    }

    // Map<String, List<Expense>>
    public Map<String, List<Expense>> groupByCategory(List<Expense> expenses) {
        Map<String, List<Expense>> grouped = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (expenses == null || expenses.isEmpty()) {
            return grouped;
        }
        for (Expense expense : expenses) {
            if (expense == null) {
                continue;
            }
            String category = normalizeCategory(expense.getCategory());
            if (category == null) {
                continue;
            }
            grouped.computeIfAbsent(category, k -> new ArrayList<>()).add(expense);
        }
        return grouped;
    }

    // Map<String, BigDecimal>
    public Map<String, BigDecimal> totalByCategory(List<Expense> expenses) {
        Map<String, BigDecimal> totals = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (expenses == null || expenses.isEmpty()) {
            return totals;
        }
        for (Expense expense : expenses) {
            if (expense == null) {
                continue;
            }
            String category = normalizeCategory(expense.getCategory());
            if (category == null) {
                continue;
            }
            totals.merge(category, safeAmount(expense.getAmount()), BigDecimal::add);
        }
        totals.replaceAll((k, v) -> v.setScale(2, RoundingMode.HALF_UP));
        return totals;
    }

    public Map.Entry<String, BigDecimal> topCategory(List<Expense> expenses)
            throws InsufficientDataException {
        Map<String, BigDecimal> totals = totalByCategory(expenses);
        if (totals.isEmpty()) {
            throw new InsufficientDataException("No expenses recorded, so there is no top category");
        }
        return totals.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElseThrow(() -> new InsufficientDataException("Could not determine top category"));
    }

    // Set<String>, sorted case-insensitively
    public Set<String> uniqueCategories(List<Expense> expenses) {
        Set<String> categories = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (expenses == null || expenses.isEmpty()) {
            return categories;
        }
        for (Expense expense : expenses) {
            if (expense == null) {
                continue;
            }
            String category = normalizeCategory(expense.getCategory());
            if (category != null) {
                categories.add(category);
            }
        }
        return categories;
    }

    // List<Budget> sorted with a Comparator, highest usage first
    public List<Budget> budgetsByUsage(List<Budget> budgets) {
        if (budgets == null || budgets.isEmpty()) {
            return Collections.emptyList();
        }
        return budgets.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(Budget::getUsagePercent, Comparator.reverseOrder()))
                .collect(Collectors.toList());
    }

    private List<BudgetReportItem> buildBudgetSummaries(List<Budget> budgets) {
        List<Budget> sorted = budgetsByUsage(budgets);
        if (sorted.isEmpty()) {
            return List.of();
        }
        List<BudgetReportItem> items = new ArrayList<>(sorted.size());
        for (Budget b : sorted) {
            items.add(new BudgetReportItem(
                    b.getCategory(),
                    b.getMonth(),
                    b.getLimitAmount(),
                    b.getSpentAmount(),
                    b.getRemainingAmount(),
                    b.getUsagePercent()));
        }
        return items;
    }

    private GoalSummary buildGoalSummary(List<Goal> goals) {
        if (goals == null || goals.isEmpty()) {
            return new GoalSummary(0, 0, 0, ZERO_SCALED, ZERO_SCALED, ZERO_SCALED, ZERO_SCALED);
        }
        int totalGoals = 0;
        int activeGoals = 0;
        int completedGoals = 0;
        BigDecimal totalTarget = ZERO_SCALED;
        BigDecimal totalSaved = ZERO_SCALED;
        BigDecimal totalRemaining = ZERO_SCALED;

        for (Goal goal : goals) {
            if (goal == null) {
                continue;
            }
            totalGoals++;
            if (goal.getStatus() == GoalStatus.COMPLETED) {
                completedGoals++;
            } else {
                activeGoals++;
            }
            BigDecimal target = safeAmount(goal.getTargetAmount());
            BigDecimal saved = safeAmount(goal.getSavedAmount());
            BigDecimal remaining = target.subtract(saved);
            if (remaining.signum() < 0) {
                remaining = ZERO_SCALED;
            }
            totalTarget = totalTarget.add(target);
            totalSaved = totalSaved.add(saved);
            totalRemaining = totalRemaining.add(remaining);
        }

        BigDecimal overallProgress = totalTarget.signum() == 0
                ? ZERO_SCALED
                : totalSaved.multiply(HUNDRED).divide(totalTarget, 2, RoundingMode.HALF_UP);

        return new GoalSummary(
                totalGoals,
                activeGoals,
                completedGoals,
                totalTarget.setScale(2, RoundingMode.HALF_UP),
                totalSaved.setScale(2, RoundingMode.HALF_UP),
                totalRemaining.setScale(2, RoundingMode.HALF_UP),
                overallProgress);
    }

    private static String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        return category.trim();
    }

    private static BigDecimal safeAmount(BigDecimal amount) {
        return amount == null ? ZERO_SCALED : amount;
    }

    @FunctionalInterface
    private interface ReadOnlyWork<T> {
        T execute(Connection conn) throws SQLException;
    }

    private <T> T executeReadOnlyTransaction(String targetLabel, ReadOnlyWork<T> work) {
        boolean committed = false;
        T result = null;
        try (Connection conn = DBConnectionUtil.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            boolean originalReadOnly = conn.isReadOnly();
            boolean commitAttempted = false;
            boolean rolledBack = false;
            Throwable primaryError = null;
            try {
                if (!originalReadOnly) {
                    conn.setReadOnly(true);
                }
                if (originalAutoCommit) {
                    conn.setAutoCommit(false);
                }

                result = work.execute(conn);

                commitAttempted = true;
                conn.commit();
                committed = true;
            } catch (SQLException | RuntimeException e) {
                primaryError = e;
                if (!committed) {
                    try {
                        conn.rollback();
                        rolledBack = true;
                    } catch (SQLException rollbackEx) {
                        e.addSuppressed(rollbackEx);
                    }
                }
                if (commitAttempted && !committed) {
                    DataAccessException uncertainEx = new DataAccessException(
                            "Read-only report transaction commit failed", e);
                    primaryError = uncertainEx;
                    throw uncertainEx;
                }
                throw e;
            } finally {
                boolean safeToRestore = committed || (!commitAttempted && rolledBack);
                if (safeToRestore) {
                    if (originalAutoCommit) {
                        try {
                            conn.setAutoCommit(true);
                        } catch (SQLException autoCommitEx) {
                            if (primaryError != null) {
                                primaryError.addSuppressed(autoCommitEx);
                            } else if (committed) {
                                System.err.println("Post-commit auto-commit restoration warning for "
                                        + targetLabel + ": " + autoCommitEx.getMessage());
                            } else {
                                throw autoCommitEx;
                            }
                        }
                    }
                    if (!originalReadOnly) {
                        try {
                            conn.setReadOnly(false);
                        } catch (SQLException readOnlyEx) {
                            if (primaryError != null) {
                                primaryError.addSuppressed(readOnlyEx);
                            } else if (committed) {
                                System.err.println("Post-commit read-only restoration warning for "
                                        + targetLabel + ": " + readOnlyEx.getMessage());
                            } else {
                                throw readOnlyEx;
                            }
                        }
                    }
                }
            }
        } catch (SQLException e) {
            if (!committed) {
                throw new DataAccessException("Failed to execute read-only report transaction", e);
            }
            System.err.println("Post-commit connection cleanup warning for "
                    + targetLabel + ": " + e.getMessage());
        }
        return result;
    }
}
