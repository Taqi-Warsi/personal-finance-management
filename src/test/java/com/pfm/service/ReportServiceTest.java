package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.GoalDao;
import com.pfm.exception.InsufficientDataException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.Budget;
import com.pfm.model.BudgetReportItem;
import com.pfm.model.Expense;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.FinancialReport;
import com.pfm.model.Goal;
import com.pfm.model.GoalSummary;
import com.pfm.model.Role;
import com.pfm.model.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ReportServiceTest {

    private final ExpenseDao expenseDao = new ExpenseDao();
    private final BudgetDao budgetDao = new BudgetDao();
    private final GoalDao goalDao = new GoalDao();
    private final ReportService reportService = new ReportService(expenseDao, budgetDao, goalDao);
    private final User validUser = new User(10, "Report User", "report@pfm-test.local", "hash");

    @Test
    void generateUserReport_unauthorizedOrInvalidActors_rejected() {
        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);
        Admin admin = new Admin(1, "Admin", "admin@pfm-test.local", "hash");
        FinancialAdvisor advisor = new FinancialAdvisor(2, "Advisor", "adv@pfm-test.local", "hash");
        User zeroIdUser = new User(0, "Zero", "zero@pfm-test.local", "hash");
        User negativeIdUser = new User(-3, "Negative", "neg@pfm-test.local", "hash");
        AppUser noReportPermissionUser = new AppUser(15, "Restricted", "rest@pfm-test.local", "hash", Role.USER) {
            @Override
            public String getDashboardSummary() {
                return "Restricted";
            }

            @Override
            public List<String> getPermissions() {
                return List.of("TRACK_EXPENSES");
            }
        };

        assertThrows(UnauthorizedAccessException.class,
                () -> reportService.generateUserReport(null, start, end));
        assertThrows(UnauthorizedAccessException.class,
                () -> reportService.generateUserReport(admin, start, end));
        assertThrows(UnauthorizedAccessException.class,
                () -> reportService.generateUserReport(advisor, start, end));
        assertThrows(UnauthorizedAccessException.class,
                () -> reportService.generateUserReport(noReportPermissionUser, start, end));
        assertThrows(UnauthorizedAccessException.class,
                () -> reportService.generateUserReport(admin, YearMonth.of(2026, 12)));

        assertThrows(IllegalArgumentException.class,
                () -> reportService.generateUserReport(zeroIdUser, start, end));
        assertThrows(IllegalArgumentException.class,
                () -> reportService.generateUserReport(negativeIdUser, start, end));
    }

    @Test
    void generateUserReport_invalidDateBoundaries_rejected() {
        LocalDate date = LocalDate.of(2026, 12, 15);

        assertThrows(IllegalArgumentException.class,
                () -> reportService.generateUserReport(validUser, null, date));
        assertThrows(IllegalArgumentException.class,
                () -> reportService.generateUserReport(validUser, date, null));
        assertThrows(IllegalArgumentException.class,
                () -> reportService.generateUserReport(validUser, date.plusDays(1), date));
        assertThrows(IllegalArgumentException.class,
                () -> reportService.generateUserReport(validUser, (YearMonth) null));
    }

    @Test
    void legacyInMemoryMethods_nullListsElementsFieldsAndCaseNormalization_handledSafely() throws Exception {
        assertTrue(reportService.groupByCategory(null).isEmpty());
        assertTrue(reportService.totalByCategory(null).isEmpty());
        assertTrue(reportService.uniqueCategories(null).isEmpty());
        assertTrue(reportService.budgetsByUsage(null).isEmpty());

        assertThrows(InsufficientDataException.class, () -> reportService.topCategory(null));
        assertThrows(InsufficientDataException.class, () -> reportService.topCategory(List.of()));
        assertThrows(InsufficientDataException.class, () -> reportService.topCategory(Arrays.asList(
                null,
                new Expense(1, 10, null, new BigDecimal("10.00"), LocalDate.now(), null),
                new Expense(2, 10, "   ", new BigDecimal("20.00"), LocalDate.now(), null))));

        List<Expense> mixed = Arrays.asList(
                null,
                new Expense(1, 10, "  Food  ", new BigDecimal("100.1"), LocalDate.of(2026, 12, 1), null),
                new Expense(2, 10, "food", new BigDecimal("49.90"), LocalDate.of(2026, 12, 2), null),
                new Expense(3, 10, "Travel", null, LocalDate.of(2026, 12, 3), null),
                new Expense(4, 10, "  ", new BigDecimal("999.00"), LocalDate.of(2026, 12, 4), null),
                new Expense(5, 10, null, new BigDecimal("50.00"), LocalDate.of(2026, 12, 5), null));

        Map<String, List<Expense>> grouped = reportService.groupByCategory(mixed);
        assertEquals(2, grouped.size());
        assertEquals(2, grouped.get("FOOD").size());
        assertEquals(1, grouped.get("travel").size());

        Map<String, BigDecimal> totals = reportService.totalByCategory(mixed);
        assertEquals(new BigDecimal("150.00"), totals.get("food"));
        assertEquals(new BigDecimal("0.00"), totals.get("Travel"));
        assertEquals(2, totals.get("Travel").scale());

        Map.Entry<String, BigDecimal> top = reportService.topCategory(mixed);
        assertTrue("Food".equalsIgnoreCase(top.getKey()));
        assertEquals(new BigDecimal("150.00"), top.getValue());

        Set<String> unique = reportService.uniqueCategories(mixed);
        assertEquals(2, unique.size());
        assertTrue(unique.contains("food"));
        assertTrue(unique.contains("travel"));
    }

    @Test
    void budgetCalculations_underAtOverAndZeroLimit_exactBigDecimalScale2() throws Exception {
        Budget under = new Budget(1, 10, "Food", "2026-12", new BigDecimal("1000.00"));
        under.setSpentAmount(new BigDecimal("250.00"));
        assertEquals(new BigDecimal("750.00"), under.getRemainingAmount());
        assertEquals(new BigDecimal("25.00"), under.getUsagePercent());
        assertFalse(under.isExceeded());

        Budget atLimit = new Budget(2, 10, "Travel", "2026-12", new BigDecimal("500.00"));
        atLimit.setSpentAmount(new BigDecimal("500.00"));
        assertEquals(new BigDecimal("0.00"), atLimit.getRemainingAmount());
        assertEquals(new BigDecimal("100.00"), atLimit.getUsagePercent());
        assertFalse(atLimit.isExceeded());

        Budget over = new Budget(3, 10, "Shopping", "2026-12", new BigDecimal("300.00"));
        over.setSpentAmount(new BigDecimal("400.00"));
        assertEquals(new BigDecimal("-100.00"), over.getRemainingAmount());
        assertEquals(new BigDecimal("133.33"), over.getUsagePercent());
        assertTrue(over.isExceeded());

        // Exercise zero-limit defensive branch directly
        Budget zeroLimit = new Budget(4, 10, "Misc", "2026-12", new BigDecimal("1.00"));
        Field limitField = Budget.class.getDeclaredField("limitAmount");
        limitField.setAccessible(true);
        limitField.set(zeroLimit, BigDecimal.ZERO.setScale(2));
        assertEquals(new BigDecimal("0.00"), zeroLimit.getUsagePercent());
        assertEquals(2, zeroLimit.getUsagePercent().scale());
        assertEquals(new BigDecimal("0.00"), zeroLimit.getRemainingAmount());

        List<Budget> sorted = reportService.budgetsByUsage(Arrays.asList(under, null, over, atLimit));
        assertEquals(3, sorted.size());
        assertEquals("Shopping", sorted.get(0).getCategory());
        assertEquals("Travel", sorted.get(1).getCategory());
        assertEquals("Food", sorted.get(2).getCategory());
    }

    @Test
    void buildUserReport_emptyAndPopulatedDataAndImmutability_correctTotalsAndScale() {
        LocalDate start = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);

        FinancialReport empty = reportService.buildUserReport(10, start, end, List.of(), List.of(), List.of());
        assertEquals(10, empty.getUserId());
        assertEquals(new BigDecimal("0.00"), empty.getTotalExpenses());
        assertTrue(empty.getMonthlyExpenses().isEmpty());
        assertTrue(empty.getExpensesByCategory().isEmpty());
        assertNull(empty.getTopExpenseCategory());
        assertTrue(empty.getBudgetSummaries().isEmpty());
        assertEquals(0, empty.getGoalSummary().getTotalGoals());
        assertEquals(new BigDecimal("0.00"), empty.getGoalSummary().getTotalTargetAmount());
        assertEquals(new BigDecimal("0.00"), empty.getGoalSummary().getTotalSavedAmount());
        assertEquals(new BigDecimal("0.00"), empty.getGoalSummary().getTotalRemainingAmount());
        assertEquals(new BigDecimal("0.00"), empty.getGoalSummary().getOverallProgressPercent());

        List<Expense> expenses = List.of(
                new Expense(1, 10, "Food", new BigDecimal("100.125"), LocalDate.of(2026, 11, 15), null),
                new Expense(2, 10, "food", new BigDecimal("50.00"), LocalDate.of(2026, 12, 1), null),
                new Expense(3, 10, "Rent", new BigDecimal("500.00"), LocalDate.of(2026, 12, 5), null));

        Budget rent = new Budget(1, 10, "Rent", "2026-12", new BigDecimal("500.00"));
        rent.setSpentAmount(new BigDecimal("500.00"));
        Budget food = new Budget(2, 10, "Food", "2026-12", new BigDecimal("100.00"));
        food.setSpentAmount(new BigDecimal("150.00"));

        Goal active = new Goal(1, 10, "Laptop", null, new BigDecimal("300.00"), null);
        active.setSavedAmount(new BigDecimal("100.00"));
        Goal completed = new Goal(2, 10, "Phone", null, new BigDecimal("100.00"), null);
        completed.setSavedAmount(new BigDecimal("100.00"));

        FinancialReport report = reportService.buildUserReport(
                10, start, end, expenses, List.of(rent, food), List.of(active, completed));

        assertEquals(new BigDecimal("650.13"), report.getTotalExpenses());
        assertEquals(new BigDecimal("100.13"), report.getMonthlyExpenses().get(YearMonth.of(2026, 11)));
        assertEquals(new BigDecimal("550.00"), report.getMonthlyExpenses().get(YearMonth.of(2026, 12)));
        assertEquals(new BigDecimal("150.13"), report.getExpensesByCategory().get("food"));
        assertEquals(new BigDecimal("500.00"), report.getExpensesByCategory().get("Rent"));
        assertEquals("Rent", report.getTopExpenseCategory());

        List<BudgetReportItem> budgetItems = report.getBudgetSummaries();
        assertEquals(2, budgetItems.size());
        assertEquals("Food", budgetItems.get(0).getCategory());
        assertEquals(new BigDecimal("-50.00"), budgetItems.get(0).getRemainingAmount());
        assertEquals(new BigDecimal("150.00"), budgetItems.get(0).getUsagePercent());
        assertTrue(budgetItems.get(0).isExceeded());
        assertEquals("Rent", budgetItems.get(1).getCategory());
        assertEquals(new BigDecimal("0.00"), budgetItems.get(1).getRemainingAmount());
        assertFalse(budgetItems.get(1).isExceeded());

        GoalSummary gs = report.getGoalSummary();
        assertEquals(2, gs.getTotalGoals());
        assertEquals(1, gs.getActiveGoals());
        assertEquals(1, gs.getCompletedGoals());
        assertEquals(new BigDecimal("400.00"), gs.getTotalTargetAmount());
        assertEquals(new BigDecimal("200.00"), gs.getTotalSavedAmount());
        assertEquals(new BigDecimal("200.00"), gs.getTotalRemainingAmount());
        assertEquals(new BigDecimal("50.00"), gs.getOverallProgressPercent());

        assertThrows(UnsupportedOperationException.class,
                () -> report.getMonthlyExpenses().put(YearMonth.of(2027, 1), BigDecimal.ONE));
        assertThrows(UnsupportedOperationException.class,
                () -> report.getExpensesByCategory().put("Other", BigDecimal.ONE));
        assertThrows(UnsupportedOperationException.class,
                () -> report.getBudgetSummaries().clear());
    }

    @Test
    void reportingDaoQueries_nullAndInvalidRangeArguments_rejected() {
        Connection stubConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> null);
        LocalDate d1 = LocalDate.of(2026, 12, 1);
        LocalDate d2 = LocalDate.of(2026, 12, 31);

        assertThrows(IllegalArgumentException.class, () -> expenseDao.findByUserId(null, 1));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.findByUserIdAndDateRange(null, 1, d1, d2));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.findByUserIdAndDateRange(stubConn, 1, null, d2));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.findByUserIdAndDateRange(stubConn, 1, d1, null));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.findByUserIdAndDateRange(stubConn, 1, d2, d1));

        assertThrows(IllegalArgumentException.class, () -> budgetDao.findByUserId(null, 1));
        assertThrows(IllegalArgumentException.class,
                () -> budgetDao.findByUserIdAndMonthRange(null, 1, "2026-01", "2026-12"));
        assertThrows(IllegalArgumentException.class,
                () -> budgetDao.findByUserIdAndMonthRange(stubConn, 1, null, "2026-12"));
        assertThrows(IllegalArgumentException.class,
                () -> budgetDao.findByUserIdAndMonthRange(stubConn, 1, "2026-01", "bad-month"));
        assertThrows(IllegalArgumentException.class,
                () -> budgetDao.findByUserIdAndMonthRange(stubConn, 1, "2026-12", "2026-01"));

        assertThrows(IllegalArgumentException.class, () -> goalDao.findByUserId(null, 1));
    }
}
