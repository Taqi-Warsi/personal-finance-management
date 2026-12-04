package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.GoalDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.BudgetReportItem;
import com.pfm.model.Expense;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.FinancialReport;
import com.pfm.model.Goal;
import com.pfm.model.GoalSummary;
import com.pfm.model.User;
import com.pfm.util.DBConnectionUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportServiceIntegrationTest {

    private final UserDao userDao = new UserDao();
    private final ExpenseDao expenseDao = new ExpenseDao();
    private final BudgetDao budgetDao = new BudgetDao();
    private final GoalDao goalDao = new GoalDao();
    private final BudgetService budgetService = new BudgetService();
    private final ExpenseService expenseService = new ExpenseService();
    private final GoalService goalService = new GoalService(goalDao);
    private final ReportService reportService = new ReportService(expenseDao, budgetDao, goalDao);
    private final List<Integer> createdUserIds = new ArrayList<>();

    private User user1;
    private User user2;
    private FinancialAdvisor advisor;
    private Admin admin;

    @BeforeAll
    static void verifyTestDatabase() throws SQLException {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            assertEquals("pfm_test_db", conn.getCatalog(),
                    "Tests must execute against pfm_test_db only");
        }
    }

    @BeforeEach
    void setUpUsers() {
        long suffix = System.nanoTime();
        user1 = new User(0, "Report Owner 1", "r1_" + suffix + "@pfm-test.local", "hash");
        user2 = new User(0, "Report Owner 2", "r2_" + suffix + "@pfm-test.local", "hash");
        advisor = new FinancialAdvisor(0, "Report Advisor", "radv_" + suffix + "@pfm-test.local", "hash");
        admin = new Admin(0, "Report Admin", "radm_" + suffix + "@pfm-test.local", "hash");

        userDao.save(user1);
        userDao.save(user2);
        userDao.save(advisor);
        userDao.save(admin);

        createdUserIds.add(user1.getId());
        createdUserIds.add(user2.getId());
        createdUserIds.add(advisor.getId());
        createdUserIds.add(admin.getId());
    }

    @AfterEach
    void cleanUp() {
        for (Integer uid : createdUserIds) {
            userDao.delete(uid);
        }
        createdUserIds.clear();
    }

    @Test
    void generateUserReport_inclusiveDateRange_monthlyCategoryBudgetsAndNoDoubleCounting() throws Exception {
        LocalDate start = LocalDate.of(2026, 11, 15);
        LocalDate end = LocalDate.of(2026, 12, 20);

        // Budgets across Nov, Dec (overlapping), and Oct (outside range)
        budgetService.createBudget(user1, "Food", "2026-10", new BigDecimal("500.00"));
        budgetService.createBudget(user1, "Food", "2026-11", new BigDecimal("400.00"));
        budgetService.createBudget(user1, "Travel", "2026-12", new BigDecimal("300.00"));
        budgetService.createBudget(user1, "Utilities", "2026-12", new BigDecimal("200.00"));

        // Outside range (must be excluded from expenses, though Nov budget uses full month spent_amount)
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Food", new BigDecimal("100.00"),
                LocalDate.of(2026, 11, 14), "Day before start"));
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Food", new BigDecimal("999.00"),
                LocalDate.of(2026, 12, 21), "Day after end"));

        // Inside range: exact startDate, middle, exact endDate
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Food", new BigDecimal("150.00"),
                start, "Start boundary"));
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "food", new BigDecimal("50.00"),
                LocalDate.of(2026, 11, 30), "Lowercase category"));
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Travel", new BigDecimal("300.00"),
                LocalDate.of(2026, 12, 10), "Exact budget limit"));
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Utilities", new BigDecimal("250.00"),
                end, "End boundary overspend"));

        // Different user's expense in same range (must never appear in user1's report)
        expenseService.addExpense(user2, new Expense(0, user2.getId(), "Food", new BigDecimal("5000.00"),
                LocalDate.of(2026, 12, 1), "Other user"));

        FinancialReport report = reportService.generateUserReport(user1, start, end);

        assertEquals(user1.getId(), report.getUserId());
        assertEquals(start, report.getStartDate());
        assertEquals(end, report.getEndDate());

        // 150 + 50 + 300 + 250 = 750.00 (no budget.spent_amount double-counting)
        assertEquals(new BigDecimal("750.00"), report.getTotalExpenses());
        assertEquals(new BigDecimal("200.00"), report.getMonthlyExpenses().get(YearMonth.of(2026, 11)));
        assertEquals(new BigDecimal("550.00"), report.getMonthlyExpenses().get(YearMonth.of(2026, 12)));
        assertEquals(2, report.getMonthlyExpenses().size());

        assertEquals(new BigDecimal("200.00"), report.getExpensesByCategory().get("Food"));
        assertEquals(new BigDecimal("300.00"), report.getExpensesByCategory().get("Travel"));
        assertEquals(new BigDecimal("250.00"), report.getExpensesByCategory().get("Utilities"));
        assertEquals("Travel", report.getTopExpenseCategory());

        // Budgets overlapping 2026-11..2026-12 (Oct excluded), sorted by usage% desc:
        // Utilities (125.00%), Travel (100.00%), Food Nov (75.00% = 100+150+50 of 400)
        List<BudgetReportItem> budgets = report.getBudgetSummaries();
        assertEquals(3, budgets.size());

        BudgetReportItem utilities = budgets.get(0);
        assertEquals("Utilities", utilities.getCategory());
        assertEquals("2026-12", utilities.getMonth());
        assertEquals(new BigDecimal("200.00"), utilities.getLimitAmount());
        assertEquals(new BigDecimal("250.00"), utilities.getSpentAmount());
        assertEquals(new BigDecimal("-50.00"), utilities.getRemainingAmount());
        assertEquals(new BigDecimal("125.00"), utilities.getUsagePercent());
        assertTrue(utilities.isExceeded());

        BudgetReportItem travel = budgets.get(1);
        assertEquals("Travel", travel.getCategory());
        assertEquals(new BigDecimal("0.00"), travel.getRemainingAmount());
        assertEquals(new BigDecimal("100.00"), travel.getUsagePercent());
        assertFalse(travel.isExceeded());

        BudgetReportItem foodNov = budgets.get(2);
        assertEquals("Food", foodNov.getCategory());
        assertEquals("2026-11", foodNov.getMonth());
        assertEquals(new BigDecimal("300.00"), foodNov.getSpentAmount());
        assertEquals(new BigDecimal("100.00"), foodNov.getRemainingAmount());
        assertEquals(new BigDecimal("75.00"), foodNov.getUsagePercent());
        assertFalse(foodNov.isExceeded());
    }

    @Test
    void generateUserReport_yearMonthOverload_andGoalCumulativeSummary() throws Exception {
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Food", new BigDecimal("120.00"),
                LocalDate.of(2026, 12, 1), "Dec 1"));
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Food", new BigDecimal("80.00"),
                LocalDate.of(2026, 12, 31), "Dec 31"));
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Food", new BigDecimal("400.00"),
                LocalDate.of(2027, 1, 1), "Jan 1 excluded"));

        Goal g1 = goalService.createGoal(user1, "Laptop", null, new BigDecimal("1000.00"), null);
        Goal g2 = goalService.createGoal(user1, "Trip", null, new BigDecimal("500.00"), null);
        goalService.addSavings(user1, g1.getId(), new BigDecimal("250.00"));
        goalService.addSavings(user1, g2.getId(), new BigDecimal("500.00"));

        // user2 goal must not leak into user1 summary
        Goal otherGoal = goalService.createGoal(user2, "House", null, new BigDecimal("50000.00"), null);
        goalService.addSavings(user2, otherGoal.getId(), new BigDecimal("10000.00"));

        FinancialReport decReport = reportService.generateUserReport(user1, YearMonth.of(2026, 12));
        assertEquals(LocalDate.of(2026, 12, 1), decReport.getStartDate());
        assertEquals(LocalDate.of(2026, 12, 31), decReport.getEndDate());
        assertEquals(new BigDecimal("200.00"), decReport.getTotalExpenses());

        GoalSummary gs = decReport.getGoalSummary();
        assertEquals(2, gs.getTotalGoals());
        assertEquals(1, gs.getActiveGoals());
        assertEquals(1, gs.getCompletedGoals());
        assertEquals(new BigDecimal("1500.00"), gs.getTotalTargetAmount());
        assertEquals(new BigDecimal("750.00"), gs.getTotalSavedAmount());
        assertEquals(new BigDecimal("750.00"), gs.getTotalRemainingAmount());
        assertEquals(new BigDecimal("50.00"), gs.getOverallProgressPercent());
    }

    @Test
    void generateUserReport_emptyDataOwnershipIsolationAndRoleEnforcement() throws Exception {
        // Populate data for user1 only
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Rent", new BigDecimal("1000.00"),
                LocalDate.of(2026, 12, 5), null));
        budgetService.createBudget(user1, "Rent", "2026-12", new BigDecimal("1200.00"));
        goalService.createGoal(user1, "Emergency", null, new BigDecimal("2000.00"), null);

        // user2 has zero records -> empty valid report, zero leakage from user1
        FinancialReport user2Report = reportService.generateUserReport(user2, YearMonth.of(2026, 12));
        assertEquals(user2.getId(), user2Report.getUserId());
        assertEquals(new BigDecimal("0.00"), user2Report.getTotalExpenses());
        assertTrue(user2Report.getMonthlyExpenses().isEmpty());
        assertTrue(user2Report.getExpensesByCategory().isEmpty());
        assertNull(user2Report.getTopExpenseCategory());
        assertTrue(user2Report.getBudgetSummaries().isEmpty());
        assertEquals(0, user2Report.getGoalSummary().getTotalGoals());
        assertEquals(new BigDecimal("0.00"), user2Report.getGoalSummary().getOverallProgressPercent());

        // Admin and FinancialAdvisor (even implementing Reportable) cannot generate user reports
        assertThrows(UnauthorizedAccessException.class,
                () -> reportService.generateUserReport(admin, YearMonth.of(2026, 12)));
        assertThrows(UnauthorizedAccessException.class,
                () -> reportService.generateUserReport(advisor, YearMonth.of(2026, 12)));
    }
}
