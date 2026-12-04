package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.Expense;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Role;
import com.pfm.model.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExpenseServiceTest {

    private static final LocalDate DEC_DATE = LocalDate.of(2026, 12, 10);

    private final ExpenseDao expenseDao = new ExpenseDao();
    private final BudgetDao budgetDao = new BudgetDao();
    private final UserDao userDao = new UserDao();
    private final ExpenseService expenseService = new ExpenseService(expenseDao, budgetDao, userDao);

    private final User validUser = new User(10, "Expense User", "expense@pfm-test.local", "hash");
    private final User otherUser = new User(20, "Other User", "other@pfm-test.local", "hash");
    private final Admin admin = new Admin(1, "Admin", "admin@pfm-test.local", "hash");
    private final FinancialAdvisor advisor = new FinancialAdvisor(2, "Advisor", "adv@pfm-test.local", "hash");

    @Test
    void expenseOperations_unauthorizedActors_rejected() {
        Expense sample = new Expense(0, validUser.getId(), "Food", new BigDecimal("25.00"), DEC_DATE, "Lunch");
        AppUser userWithoutTrackExpenses = new AppUser(10, "Restricted", "r@pfm.local", "hash", Role.USER) {
            @Override public String getDashboardSummary() { return ""; }
            @Override public List<String> getPermissions() { return List.of("SET_BUDGETS"); }
        };

        for (AppUser badActor : new AppUser[]{null, admin, advisor, userWithoutTrackExpenses}) {
            assertThrows(UnauthorizedAccessException.class, () -> expenseService.addExpense(badActor, sample));
            assertThrows(UnauthorizedAccessException.class, () -> expenseService.getExpenseById(badActor, 1));
            assertThrows(UnauthorizedAccessException.class, () -> expenseService.getExpensesByUser(badActor));
            assertThrows(UnauthorizedAccessException.class,
                    () -> expenseService.getExpensesByDateRange(badActor, DEC_DATE, DEC_DATE));
            assertThrows(UnauthorizedAccessException.class,
                    () -> expenseService.updateExpense(badActor, 1, sample));
            assertThrows(UnauthorizedAccessException.class, () -> expenseService.deleteExpense(badActor, 1));
        }

        // Cross-user DTO userId on addExpense and updateExpense must fail before any DB call
        Expense foreignDto = new Expense(0, otherUser.getId(), "Food", new BigDecimal("25.00"), DEC_DATE, "Spoof");
        assertThrows(UnauthorizedAccessException.class, () -> expenseService.addExpense(validUser, foreignDto));
        assertThrows(UnauthorizedAccessException.class, () -> expenseService.updateExpense(validUser, 5, foreignDto));
    }

    @Test
    void expenseOperations_invalidIdsAndDateBounds_rejected() {
        User zeroIdUser = new User(0, "Zero", "z@pfm-test.local", "hash");
        User negativeIdUser = new User(-4, "Neg", "n@pfm-test.local", "hash");
        Expense validExpense = new Expense(0, validUser.getId(), "Food", new BigDecimal("25.00"), DEC_DATE, "Lunch");

        assertThrows(IllegalArgumentException.class, () -> expenseService.addExpense(zeroIdUser, validExpense));
        assertThrows(IllegalArgumentException.class, () -> expenseService.addExpense(negativeIdUser, validExpense));
        assertThrows(IllegalArgumentException.class, () -> expenseService.getExpensesByUser(zeroIdUser));

        assertThrows(IllegalArgumentException.class, () -> expenseService.getExpenseById(validUser, 0));
        assertThrows(IllegalArgumentException.class, () -> expenseService.getExpenseById(validUser, -1));
        assertThrows(IllegalArgumentException.class,
                () -> expenseService.updateExpense(validUser, 0, validExpense));
        assertThrows(IllegalArgumentException.class, () -> expenseService.deleteExpense(validUser, -2));
        assertThrows(IllegalArgumentException.class, () -> expenseService.updateExpense(
                validUser, 5, new Expense(9, validUser.getId(), "Food", new BigDecimal("25.00"), DEC_DATE, "Mismatch")));

        assertThrows(IllegalArgumentException.class,
                () -> expenseService.getExpensesByDateRange(validUser, null, DEC_DATE));
        assertThrows(IllegalArgumentException.class,
                () -> expenseService.getExpensesByDateRange(validUser, DEC_DATE, null));
        assertThrows(IllegalArgumentException.class,
                () -> expenseService.getExpensesByDateRange(validUser, DEC_DATE.plusDays(1), DEC_DATE));
    }

    @Test
    void addAndUpdateExpense_invalidPayloadFields_rejected() {
        assertThrows(InvalidBudgetException.class, () -> expenseService.addExpense(validUser, null));
        assertThrows(InvalidBudgetException.class, () -> expenseService.updateExpense(validUser, 1, null));

        for (Expense bad : new Expense[]{
                new Expense(0, validUser.getId(), null, new BigDecimal("10.00"), DEC_DATE, "Null cat"),
                new Expense(0, validUser.getId(), "   ", new BigDecimal("10.00"), DEC_DATE, "Blank cat"),
                new Expense(0, validUser.getId(), "c".repeat(51), new BigDecimal("10.00"), DEC_DATE, "Long cat"),
                new Expense(0, validUser.getId(), "Food", null, DEC_DATE, "Null amt"),
                new Expense(0, validUser.getId(), "Food", BigDecimal.ZERO, DEC_DATE, "Zero amt"),
                new Expense(0, validUser.getId(), "Food", new BigDecimal("-5.00"), DEC_DATE, "Neg amt"),
                new Expense(0, validUser.getId(), "Food", new BigDecimal("10.123"), DEC_DATE, "Scale 3"),
                new Expense(0, validUser.getId(), "Food", new BigDecimal("100000000.00"), DEC_DATE, "Max+"),
                new Expense(0, validUser.getId(), "Food", new BigDecimal("10.00"), null, "Null date"),
                new Expense(0, validUser.getId(), "Food", new BigDecimal("10.00"),
                        LocalDate.of(999, 12, 31), "Pre-1000 year"),
                new Expense(0, validUser.getId(), "Food", new BigDecimal("10.00"), DEC_DATE, "n".repeat(256))
        }) {
            assertThrows(InvalidBudgetException.class, () -> expenseService.addExpense(validUser, bad));
            assertThrows(InvalidBudgetException.class, () -> expenseService.updateExpense(validUser, 1, bad));
        }
    }

    @Test
    void expenseModel_normalizationAndBounds_enforced() {
        Expense exp = new Expense(1, 10, "  Food  ", new BigDecimal("100.500"), DEC_DATE, "  Team lunch  ");
        exp.validate();
        assertEquals("Food", exp.getCategory());
        assertEquals(new BigDecimal("100.50"), exp.getAmount());
        assertEquals(2, exp.getAmount().scale());
        assertEquals("Team lunch", exp.getNote());

        Expense nullNote = new Expense(2, 10, "c".repeat(50), new BigDecimal("99999999.99"), DEC_DATE, null);
        nullNote.validate();
        assertNull(nullNote.getNote());
        assertEquals(new BigDecimal("99999999.99"), nullNote.getAmount());

        assertThrows(IllegalArgumentException.class, () -> exp.setCategory("x".repeat(51)));
        assertThrows(IllegalArgumentException.class, () -> exp.setAmount(new BigDecimal("12.345")));
        assertThrows(IllegalArgumentException.class, () -> exp.setAmount(new BigDecimal("100000000.00")));
        assertThrows(IllegalArgumentException.class, () -> exp.setExpenseDate(null));
        assertThrows(IllegalArgumentException.class, () -> exp.setNote("n".repeat(256)));
    }

    @Test
    void expenseDao_nullAndInvalidArguments_rejected() {
        Expense valid = new Expense(1, 10, "Food", new BigDecimal("25.00"), DEC_DATE, "Lunch");
        Connection stubConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> null);

        assertThrows(IllegalArgumentException.class, () -> expenseDao.save(null));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.save(null, valid));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.save(stubConn, null));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.findById(null, 1));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.findByIdAndUserId(null, 1, 10));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.findByIdAndUserIdForUpdate(null, 1, 10));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.findByUserId(null, 10));
        assertThrows(IllegalArgumentException.class,
                () -> expenseDao.findByUserIdAndDateRange(null, 10, DEC_DATE, DEC_DATE));
        assertThrows(IllegalArgumentException.class,
                () -> expenseDao.sumAmountByUserCategoryMonth(null, 10, "Food", "2026-12"));
        assertThrows(IllegalArgumentException.class,
                () -> expenseDao.sumAmountByUserCategoryMonth(stubConn, 10, "Food", "bad-month"));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.update(null));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.update(null, 1, 10, valid));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.update(stubConn, 1, 10, null));
        assertThrows(IllegalArgumentException.class, () -> expenseDao.delete(null, 1, 10));
    }
}
