package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.Budget;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Role;
import com.pfm.model.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BudgetServiceTest {

    private final BudgetDao budgetDao = new BudgetDao();
    private final ExpenseDao expenseDao = new ExpenseDao();
    private final UserDao userDao = new UserDao();
    private final BudgetService budgetService = new BudgetService(budgetDao, expenseDao, userDao);

    private final User validUser = new User(10, "Budget User", "budget@pfm-test.local", "hash");
    private final Admin admin = new Admin(1, "Admin", "admin@pfm-test.local", "hash");
    private final FinancialAdvisor advisor = new FinancialAdvisor(2, "Advisor", "adv@pfm-test.local", "hash");

    @Test
    void budgetOperations_unauthorizedActors_rejected() {
        YearMonth dec = YearMonth.of(2026, 12);
        AppUser userWithoutSetBudgets = new AppUser(10, "Restricted", "r@pfm.local", "hash", Role.USER) {
            @Override public String getDashboardSummary() { return ""; }
            @Override public List<String> getPermissions() { return List.of("TRACK_EXPENSES"); }
        };

        for (AppUser badActor : new AppUser[]{null, admin, advisor, userWithoutSetBudgets}) {
            assertThrows(UnauthorizedAccessException.class,
                    () -> budgetService.createBudget(badActor, "Food", "2026-12", new BigDecimal("500.00")));
            assertThrows(UnauthorizedAccessException.class,
                    () -> budgetService.getBudgetById(badActor, 1));
            assertThrows(UnauthorizedAccessException.class,
                    () -> budgetService.getBudgetsByUser(badActor));
            assertThrows(UnauthorizedAccessException.class,
                    () -> budgetService.getBudgetsByMonth(badActor, dec));
            assertThrows(UnauthorizedAccessException.class,
                    () -> budgetService.updateBudgetLimit(badActor, 1, new BigDecimal("800.00")));
            assertThrows(UnauthorizedAccessException.class,
                    () -> budgetService.deleteBudget(badActor, 1));
        }
    }

    @Test
    void budgetOperations_invalidActorAndBudgetIds_rejected() {
        User zeroIdUser = new User(0, "Zero", "z@pfm-test.local", "hash");
        User negativeIdUser = new User(-4, "Neg", "n@pfm-test.local", "hash");

        assertThrows(IllegalArgumentException.class,
                () -> budgetService.createBudget(zeroIdUser, "Food", "2026-12", new BigDecimal("500.00")));
        assertThrows(IllegalArgumentException.class,
                () -> budgetService.createBudget(negativeIdUser, "Food", "2026-12", new BigDecimal("500.00")));
        assertThrows(IllegalArgumentException.class,
                () -> budgetService.getBudgetsByUser(zeroIdUser));
        assertThrows(IllegalArgumentException.class,
                () -> budgetService.getBudgetsByMonth(validUser, null));

        assertThrows(IllegalArgumentException.class, () -> budgetService.getBudgetById(validUser, 0));
        assertThrows(IllegalArgumentException.class, () -> budgetService.getBudgetById(validUser, -1));
        assertThrows(IllegalArgumentException.class,
                () -> budgetService.updateBudgetLimit(validUser, 0, new BigDecimal("500.00")));
        assertThrows(IllegalArgumentException.class, () -> budgetService.deleteBudget(validUser, -2));
    }

    @Test
    void createAndUpdateBudget_invalidCategoryMonthAndMonetaryInputs_rejected() {
        // Category checks
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, null, "2026-12", new BigDecimal("500.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "   ", "2026-12", new BigDecimal("500.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "c".repeat(51), "2026-12", new BigDecimal("500.00")));

        // Month checks (4-digit YYYY-MM)
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", null, new BigDecimal("500.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "   ", new BigDecimal("500.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "2026-13", new BigDecimal("500.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "2026-1", new BigDecimal("500.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "+2026-10", new BigDecimal("500.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "10000-01", new BigDecimal("500.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "26-10", new BigDecimal("500.00")));

        // Limit checks on createBudget
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "2026-12", null));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "2026-12", BigDecimal.ZERO));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "2026-12", new BigDecimal("-50.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "2026-12", new BigDecimal("100.123")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(validUser, "Food", "2026-12", new BigDecimal("100000000.00")));

        // Limit checks on updateBudgetLimit
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.updateBudgetLimit(validUser, 1, null));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.updateBudgetLimit(validUser, 1, BigDecimal.ZERO));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.updateBudgetLimit(validUser, 1, new BigDecimal("-1.00")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.updateBudgetLimit(validUser, 1, new BigDecimal("25.999")));
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.updateBudgetLimit(validUser, 1, new BigDecimal("100000000.00")));
    }

    @Test
    void budgetModel_trailingZerosBoundsAndSpentAmountScale_enforced() {
        Budget budget = new Budget(1, 10, "  Food  ", " 2026-12 ", new BigDecimal("1000.500"));
        assertEquals("Food", budget.getCategory());
        assertEquals("2026-12", budget.getMonth());
        assertEquals(new BigDecimal("1000.50"), budget.getLimitAmount());
        assertEquals(new BigDecimal("0.00"), budget.getSpentAmount());
        assertEquals(2, budget.getSpentAmount().scale());

        Budget maxBudget = new Budget(2, 10, "c".repeat(50), "2027-01", new BigDecimal("99999999.99"));
        assertEquals(new BigDecimal("99999999.99"), maxBudget.getLimitAmount());

        maxBudget.setSpentAmount(new BigDecimal("500.000"));
        assertEquals(new BigDecimal("500.00"), maxBudget.getSpentAmount());

        assertThrows(IllegalArgumentException.class, () -> budget.setSpentAmount(null));
        assertThrows(IllegalArgumentException.class, () -> budget.setSpentAmount(new BigDecimal("-0.01")));
        assertThrows(IllegalArgumentException.class, () -> budget.setSpentAmount(new BigDecimal("10.123")));
        assertThrows(IllegalArgumentException.class, () -> budget.setSpentAmount(new BigDecimal("100000000.00")));
        assertThrows(IllegalArgumentException.class, () -> budget.setCategory("x".repeat(51)));
        assertThrows(IllegalArgumentException.class, () -> budget.setMonth("10000-01"));
    }

    @Test
    void budgetDao_nullAndInvalidArguments_rejected() {
        Budget validBudget = new Budget(1, 10, "Food", "2026-12", new BigDecimal("500.00"));
        Connection stubConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> null);

        assertThrows(IllegalArgumentException.class, () -> budgetDao.save(null));
        assertThrows(IllegalArgumentException.class, () -> budgetDao.save(null, validBudget));
        assertThrows(IllegalArgumentException.class, () -> budgetDao.save(stubConn, null));
        assertThrows(IllegalArgumentException.class, () -> budgetDao.findById(null, 1));
        assertThrows(IllegalArgumentException.class, () -> budgetDao.findByIdAndUserId(null, 1, 10));
        assertThrows(IllegalArgumentException.class, () -> budgetDao.findByIdAndUserIdForUpdate(null, 1, 10));
        assertThrows(IllegalArgumentException.class,
                () -> budgetDao.findByUserCategoryMonth(null, 10, "Food", "2026-12"));
        assertThrows(IllegalArgumentException.class,
                () -> budgetDao.findByUserCategoryMonthForUpdate(stubConn, 10, " ", "2026-12"));
        assertThrows(IllegalArgumentException.class,
                () -> budgetDao.updateLimitByIdAndUserId(null, 1, 10, new BigDecimal("600.00")));
        assertThrows(IllegalArgumentException.class,
                () -> budgetDao.updateLimitByIdAndUserId(stubConn, 1, 10, new BigDecimal("600.123")));
        assertThrows(IllegalArgumentException.class,
                () -> budgetDao.deleteByIdAndUserId(null, 1, 10));
    }
}
