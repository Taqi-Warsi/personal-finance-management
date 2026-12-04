package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.Budget;
import com.pfm.model.Expense;
import com.pfm.model.FinancialAdvisor;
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
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class BudgetServiceIntegrationTest {

    private static final String DEC_2026 = "2026-12";
    private static final String JAN_2027 = "2027-01";
    private static final LocalDate DEC_DATE = LocalDate.of(2026, 12, 10);

    private final UserDao userDao = new UserDao();
    private final BudgetDao budgetDao = new BudgetDao();
    private final ExpenseDao expenseDao = new ExpenseDao();
    private final BudgetService budgetService = new BudgetService(budgetDao, expenseDao, userDao);
    private final ExpenseService expenseService = new ExpenseService();
    private final List<Integer> createdUserIds = new ArrayList<>();

    private User user1;
    private User user2;
    private Admin admin;
    private FinancialAdvisor advisor;

    @BeforeAll
    static void verifyTestDatabase() throws SQLException {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            assertEquals("pfm_test_db", conn.getCatalog(),
                    "Tests must execute against pfm_test_db only");
        }
    }

    @BeforeEach
    void setUpAccounts() {
        long suffix = System.nanoTime();
        user1 = new User(0, "Budget Owner 1", "b1_" + suffix + "@pfm-test.local", "hash");
        user2 = new User(0, "Budget Owner 2", "b2_" + suffix + "@pfm-test.local", "hash");
        admin = new Admin(0, "Budget Admin", "badm_" + suffix + "@pfm-test.local", "hash");
        advisor = new FinancialAdvisor(0, "Budget Advisor", "badv_" + suffix + "@pfm-test.local", "hash");

        userDao.save(user1);
        userDao.save(user2);
        userDao.save(admin);
        userDao.save(advisor);

        createdUserIds.add(user1.getId());
        createdUserIds.add(user2.getId());
        createdUserIds.add(admin.getId());
        createdUserIds.add(advisor.getId());
    }

    @AfterEach
    void cleanUp() {
        for (Integer uid : createdUserIds) {
            userDao.delete(uid);
        }
        createdUserIds.clear();
    }

    @Test
    void createRetrieveUpdateAndDeleteBudget_crudBackfillAndOwnershipIsolation() throws Exception {
        // Pre-existing expenses backfilled on creation
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Food", new BigDecimal("150.00"), DEC_DATE, "Lunch"));
        expenseService.addExpense(user1, new Expense(0, user1.getId(), "Food", new BigDecimal("50.00"), DEC_DATE, "Coffee"));

        Budget foodDec = budgetService.createBudget(user1, "Food", DEC_2026, new BigDecimal("500.00"));
        Budget travelDec = budgetService.createBudget(user1, "Travel", DEC_2026, new BigDecimal("300.00"));
        Budget foodJan = budgetService.createBudget(user1, "Food", JAN_2027, new BigDecimal("600.00"));
        Budget otherUserBudget = budgetService.createBudget(user2, "Food", DEC_2026, new BigDecimal("1000.00"));

        assertTrue(foodDec.getId() > 0);
        assertEquals(new BigDecimal("200.00"), foodDec.getSpentAmount());
        assertEquals(new BigDecimal("300.00"), foodDec.getRemainingAmount());
        assertFalse(foodDec.isExceeded());

        // Duplicate budget rejected cleanly
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(user1, "Food", DEC_2026, new BigDecimal("999.00")));

        // Retrieval by ID, user (deterministic month ASC, category ASC), and month
        assertEquals(foodDec.getId(), budgetService.getBudgetById(user1, foodDec.getId()).getId());

        List<Budget> user1Budgets = budgetService.getBudgetsByUser(user1);
        assertEquals(3, user1Budgets.size());
        assertEquals(foodDec.getId(), user1Budgets.get(0).getId());
        assertEquals(travelDec.getId(), user1Budgets.get(1).getId());
        assertEquals(foodJan.getId(), user1Budgets.get(2).getId());
        assertTrue(user1Budgets.stream().noneMatch(b -> b.getId() == otherUserBudget.getId()));

        List<Budget> decBudgets = budgetService.getBudgetsByMonth(user1, YearMonth.of(2026, 12));
        assertEquals(2, decBudgets.size());
        assertEquals("Food", decBudgets.get(0).getCategory());
        assertEquals("Travel", decBudgets.get(1).getCategory());

        // Cross-user & missing budget IDOR rejections
        assertThrows(UnauthorizedAccessException.class,
                () -> budgetService.getBudgetById(user2, foodDec.getId()));
        assertThrows(UnauthorizedAccessException.class,
                () -> budgetService.getBudgetById(user1, 999_999_999));
        assertThrows(UnauthorizedAccessException.class,
                () -> budgetService.updateBudgetLimit(user2, foodDec.getId(), new BigDecimal("100.00")));
        assertThrows(UnauthorizedAccessException.class,
                () -> budgetService.deleteBudget(user2, foodDec.getId()));
        assertThrows(UnauthorizedAccessException.class,
                () -> budgetService.deleteBudget(user1, 999_999_999));

        // Lowering limit below existing spent_amount is permitted, preserves spent_amount, and flags exceeded
        Budget lowered = budgetService.updateBudgetLimit(user1, foodDec.getId(), new BigDecimal("120.00"));
        assertEquals(new BigDecimal("120.00"), lowered.getLimitAmount());
        assertEquals(new BigDecimal("200.00"), lowered.getSpentAmount());
        assertEquals(new BigDecimal("-80.00"), lowered.getRemainingAmount());
        assertTrue(lowered.isExceeded());

        // ExpenseService still updates spent_amount cleanly after limit change
        Budget afterExpense = expenseService.addExpense(
                user1,
                new Expense(0, user1.getId(), "Food", new BigDecimal("30.00"), DEC_DATE, "Snack"));
        assertEquals(new BigDecimal("230.00"), afterExpense.getSpentAmount());
        assertEquals(new BigDecimal("120.00"), afterExpense.getLimitAmount());
        assertTrue(afterExpense.isExceeded());

        // Deleting a budget preserves existing expenses
        int expenseCountBeforeDelete = expenseDao.findByUserId(user1.getId()).size();
        budgetService.deleteBudget(user1, foodDec.getId());
        assertThrows(UnauthorizedAccessException.class,
                () -> budgetService.getBudgetById(user1, foodDec.getId()));
        assertEquals(expenseCountBeforeDelete, expenseDao.findByUserId(user1.getId()).size());
    }

    @Test
    void budgetOperations_persistedForgedAndNonUserActors_rejected() {
        // Non-existent persisted user
        User ghostUser = new User(999_999_999, "Ghost", "ghost@pfm-test.local", "hash");
        assertThrows(UnauthorizedAccessException.class,
                () -> budgetService.createBudget(ghostUser, "Food", DEC_2026, new BigDecimal("500.00")));
        assertThrows(UnauthorizedAccessException.class, () -> budgetService.getBudgetsByUser(ghostUser));

        // Admin or Advisor ID wrapped inside a User object (impersonation)
        User forgedFromAdmin = new User(admin.getId(), admin.getName(), admin.getEmail(), "hash");
        User forgedFromAdvisor = new User(advisor.getId(), advisor.getName(), advisor.getEmail(), "hash");
        assertThrows(UnauthorizedAccessException.class,
                () -> budgetService.createBudget(forgedFromAdmin, "Food", DEC_2026, new BigDecimal("500.00")));
        assertThrows(UnauthorizedAccessException.class,
                () -> budgetService.getBudgetsByMonth(forgedFromAdvisor, YearMonth.of(2026, 12)));
    }

    @Test
    void budgetTransactions_simulatedFailures_rollBackCleanly() throws Exception {
        // createBudget rollback
        assertThrows(IllegalStateException.class, () -> budgetService.createBudget(
                user1, "RollbackCat", DEC_2026, new BigDecimal("500.00"), true));
        assertTrue(budgetService.getBudgetsByUser(user1).isEmpty());

        // updateBudgetLimit rollback
        Budget created = budgetService.createBudget(user1, "Food", DEC_2026, new BigDecimal("500.00"));
        assertThrows(IllegalStateException.class, () -> budgetService.updateBudgetLimit(
                user1, created.getId(), new BigDecimal("900.00"), true));
        assertEquals(new BigDecimal("500.00"),
                budgetService.getBudgetById(user1, created.getId()).getLimitAmount());

        // deleteBudget rollback
        assertThrows(IllegalStateException.class, () -> budgetService.deleteBudget(
                user1, created.getId(), true));
        assertNotNull(budgetService.getBudgetById(user1, created.getId()));
    }

    @Test
    void concurrency_budgetLimitUpdateAndExpenseMutations_serializedWithoutLostUpdates() throws Exception {
        Budget food = budgetService.createBudget(user1, "Food", DEC_2026, new BigDecimal("1000.00"));

        int expenseThreads = 4;
        CountDownLatch ready = new CountDownLatch(expenseThreads + 1);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(expenseThreads + 1);
        try {
            Future<Budget> limitFuture = pool.submit(barrierTask(ready, start,
                    () -> budgetService.updateBudgetLimit(user1, food.getId(), new BigDecimal("1500.00"))));

            List<Future<Budget>> expenseFutures = new ArrayList<>();
            for (int i = 0; i < expenseThreads; i++) {
                final int idx = i;
                expenseFutures.add(pool.submit(barrierTask(ready, start, () -> expenseService.addExpense(
                        user1,
                        new Expense(0, user1.getId(), "Food", new BigDecimal("100.00"), DEC_DATE, "E" + idx)))));
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            limitFuture.get(15, TimeUnit.SECONDS);
            for (Future<Budget> f : expenseFutures) {
                f.get(15, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        Budget finalBudget = budgetService.getBudgetById(user1, food.getId());
        assertEquals(new BigDecimal("1500.00"), finalBudget.getLimitAmount());
        assertEquals(new BigDecimal("400.00"), finalBudget.getSpentAmount());
        assertEquals(new BigDecimal("1100.00"), finalBudget.getRemainingAmount());
    }

    private <T> Callable<T> barrierTask(CountDownLatch ready, CountDownLatch start, Callable<T> work) {
        return () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Barrier start timeout");
            }
            return work.call();
        };
    }
}
