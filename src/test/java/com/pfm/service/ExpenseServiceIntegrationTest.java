package com.pfm.service;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Budget;
import com.pfm.model.Expense;
import com.pfm.model.User;
import com.pfm.util.DBConnectionUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ExpenseServiceIntegrationTest {

    private static final String DEC_2026 = "2026-12";
    private static final String JAN_2027 = "2027-01";
    private static final LocalDate DEC_DATE = LocalDate.of(2026, 12, 10);
    private static final LocalDate JAN_DATE = LocalDate.of(2027, 1, 5);

    private final UserDao userDao = new UserDao();
    private final BudgetDao budgetDao = new BudgetDao();
    private final ExpenseDao expenseDao = new ExpenseDao();
    private final BudgetService budgetService = new BudgetService();
    private final ExpenseService expenseService = new ExpenseService();

    private final List<Integer> createdUserIds = new ArrayList<>();
    private int user1Id;
    private int user2Id;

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
        User u1 = new User(0, "Test User 1", "u1_" + suffix + "@pfm-test.local", "hash1");
        User u2 = new User(0, "Test User 2", "u2_" + suffix + "@pfm-test.local", "hash2");
        userDao.save(u1);
        userDao.save(u2);
        user1Id = u1.getId();
        user2Id = u2.getId();
        createdUserIds.add(user1Id);
        createdUserIds.add(user2Id);
    }

    @AfterEach
    void cleanUp() throws SQLException {
        dropTriggerIfExists("trg_test_fail_budget_update");
        for (Integer uid : createdUserIds) {
            userDao.delete(uid);
        }
        createdUserIds.clear();
    }

    // --- Section A: Update expense ---

    @Test
    void updateExpense_sameBudgetAmountChange_appliesDeltaOnly() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Budget travel = budgetService.createBudget(user1Id, "Travel", DEC_2026, new BigDecimal("2000.00"));

        Expense foodExp = new Expense(0, user1Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Lunch");
        expenseService.addExpense(foodExp);
        expenseService.addExpense(new Expense(0, user1Id, "Travel", new BigDecimal("200.00"), DEC_DATE, "Taxi"));

        Expense updated = expenseService.updateExpense(
                user1Id,
                foodExp.getId(),
                new Expense(0, 0, "Food", new BigDecimal("450.00"), DEC_DATE, "Team lunch"));

        assertEquals(foodExp.getId(), updated.getId());
        assertEquals(user1Id, updated.getUserId());
        assertBigDecimalEquals("450.00", updated.getAmount());
        assertBigDecimalEquals("450.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertBigDecimalEquals("200.00", budgetDao.findById(travel.getId()).getSpentAmount());
        assertEquals("Team lunch", expenseDao.findById(foodExp.getId()).getNote());
        assertZeroReconciliationMismatches();
    }

    @Test
    void updateExpense_noteOnlyChange_leavesBudgetsUnchanged() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Expense foodExp = new Expense(0, user1Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Old note");
        expenseService.addExpense(foodExp);

        Expense updated = expenseService.updateExpense(
                user1Id,
                foodExp.getId(),
                new Expense(0, user1Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Updated note"));

        assertEquals("Updated note", updated.getNote());
        assertEquals("Updated note", expenseDao.findById(foodExp.getId()).getNote());
        assertBigDecimalEquals("300.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void updateExpense_categoryChange_movesSpentBetweenBudgets() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Budget travel = budgetService.createBudget(user1Id, "Travel", DEC_2026, new BigDecimal("2000.00"));

        Expense foodExp = new Expense(0, user1Id, "Food", new BigDecimal("450.00"), DEC_DATE, "Meal");
        expenseService.addExpense(foodExp);
        expenseService.addExpense(new Expense(0, user1Id, "Travel", new BigDecimal("200.00"), DEC_DATE, "Cab"));

        expenseService.updateExpense(
                user1Id,
                foodExp.getId(),
                new Expense(0, user1Id, "Travel", new BigDecimal("500.00"), DEC_DATE, "Flight"));

        Expense persisted = expenseDao.findById(foodExp.getId());
        assertEquals("Travel", persisted.getCategory());
        assertBigDecimalEquals("500.00", persisted.getAmount());
        assertBigDecimalEquals("0.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertBigDecimalEquals("700.00", budgetDao.findById(travel.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void updateExpense_monthChange_withoutAndWithTargetBudget() throws Exception {
        Budget decTravel = budgetService.createBudget(user1Id, "Travel", DEC_2026, new BigDecimal("2000.00"));
        Expense exp1 = new Expense(0, user1Id, "Travel", new BigDecimal("500.00"), DEC_DATE, "Trip 1");
        Expense exp2 = new Expense(0, user1Id, "Travel", new BigDecimal("200.00"), DEC_DATE, "Trip 2");
        expenseService.addExpense(exp1);
        expenseService.addExpense(exp2);

        // Case 1: January 2027 budget does NOT exist -> do not create it
        expenseService.updateExpense(
                user1Id,
                exp1.getId(),
                new Expense(0, user1Id, "Travel", new BigDecimal("500.00"), JAN_DATE, "Moved to Jan"));

        assertBigDecimalEquals("200.00", budgetDao.findById(decTravel.getId()).getSpentAmount());
        assertNull(findBudgetByKey(user1Id, "Travel", JAN_2027), "Missing target budget must not be created");
        assertEquals(JAN_DATE, expenseDao.findById(exp1.getId()).getExpenseDate());

        // Case 2: Create January 2027 budget after exp1 (500.00) is already in Jan, then move exp2 (200.00) into Jan
        Budget janTravel = budgetService.createBudget(user1Id, "Travel", JAN_2027, new BigDecimal("1500.00"));
        assertBigDecimalEquals("500.00", janTravel.getSpentAmount());
        expenseService.updateExpense(
                user1Id,
                exp2.getId(),
                new Expense(0, user1Id, "Travel", new BigDecimal("200.00"), JAN_DATE, "Moved to Jan"));

        assertBigDecimalEquals("0.00", budgetDao.findById(decTravel.getId()).getSpentAmount());
        assertBigDecimalEquals("700.00", budgetDao.findById(janTravel.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void updateExpense_oldBudgetMissing_newBudgetUpdatedWithoutCreatingOld() throws Exception {
        Budget newBudget = budgetService.createBudget(user1Id, "Travel", DEC_2026, new BigDecimal("1000.00"));
        Expense exp = new Expense(0, user1Id, "Hobbies", new BigDecimal("125.50"), DEC_DATE, "Books");
        expenseService.addExpense(exp);

        expenseService.updateExpense(
                user1Id,
                exp.getId(),
                new Expense(0, user1Id, "Travel", new BigDecimal("175.25"), DEC_DATE, "Train"));

        assertNull(findBudgetByKey(user1Id, "Hobbies", DEC_2026));
        assertBigDecimalEquals("175.25", budgetDao.findById(newBudget.getId()).getSpentAmount());
        assertBigDecimalEquals("175.25", expenseDao.findById(exp.getId()).getAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void updateExpense_newBudgetMissing_oldBudgetDecrementedWithoutCreatingNew() throws Exception {
        Budget oldBudget = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Expense exp = new Expense(0, user1Id, "Food", new BigDecimal("250.00"), DEC_DATE, "Groceries");
        expenseService.addExpense(exp);

        expenseService.updateExpense(
                user1Id,
                exp.getId(),
                new Expense(0, user1Id, "Utilities", new BigDecimal("320.00"), DEC_DATE, "Electric"));

        assertBigDecimalEquals("0.00", budgetDao.findById(oldBudget.getId()).getSpentAmount());
        assertNull(findBudgetByKey(user1Id, "Utilities", DEC_2026));
        assertEquals("Utilities", expenseDao.findById(exp.getId()).getCategory());
        assertZeroReconciliationMismatches();
    }

    @Test
    void updateExpense_neitherBudgetExists_updatesExpenseOnly() throws Exception {
        Expense exp = new Expense(0, user1Id, "Misc", new BigDecimal("99.95"), DEC_DATE, "Initial");
        expenseService.addExpense(exp);

        expenseService.updateExpense(
                user1Id,
                exp.getId(),
                new Expense(0, user1Id, "Gifts", new BigDecimal("149.99"), JAN_DATE, "Updated"));

        Expense persisted = expenseDao.findById(exp.getId());
        assertEquals("Gifts", persisted.getCategory());
        assertBigDecimalEquals("149.99", persisted.getAmount());
        assertEquals(JAN_DATE, persisted.getExpenseDate());
        assertTrue(budgetDao.findByUserId(user1Id).isEmpty());
    }

    @Test
    void updateExpense_nonexistentExpense_throwsUnauthorizedAndChangesNothing() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Expense candidate = new Expense(0, user1Id, "Food", new BigDecimal("50.00"), DEC_DATE, "Ghost");

        assertThrows(UnauthorizedAccessException.class,
                () -> expenseService.updateExpense(user1Id, 999_999, candidate));
        assertBigDecimalEquals("0.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertTrue(expenseDao.findByUserId(user1Id).isEmpty());
    }

    @Test
    void updateExpense_otherUsersExpense_throwsUnauthorizedAndLeavesAllDataIntact() throws Exception {
        Budget u2Food = budgetService.createBudget(user2Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Expense u2Exp = new Expense(0, user2Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Owner note");
        expenseService.addExpense(u2Exp);

        Expense hijack = new Expense(0, 0, "Food", new BigDecimal("900.00"), DEC_DATE, "Hijacked");
        assertThrows(UnauthorizedAccessException.class,
                () -> expenseService.updateExpense(user1Id, u2Exp.getId(), hijack));

        Expense persisted = expenseDao.findById(u2Exp.getId());
        assertEquals(user2Id, persisted.getUserId());
        assertBigDecimalEquals("300.00", persisted.getAmount());
        assertEquals("Owner note", persisted.getNote());
        assertBigDecimalEquals("300.00", budgetDao.findById(u2Food.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void updateExpense_validationAndDtoIdentityChecks_enforced() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Expense exp = new Expense(0, user1Id, "Food", new BigDecimal("100.00"), DEC_DATE, "Valid");
        expenseService.addExpense(exp);

        assertThrows(IllegalArgumentException.class,
                () -> expenseService.updateExpense(0, exp.getId(), exp));
        assertThrows(IllegalArgumentException.class,
                () -> expenseService.updateExpense(user1Id, 0, exp));
        assertThrows(InvalidBudgetException.class,
                () -> expenseService.updateExpense(user1Id, exp.getId(),
                        new Expense(0, user1Id, "Food", BigDecimal.ZERO, DEC_DATE, "Zero")));
        assertThrows(InvalidBudgetException.class,
                () -> expenseService.updateExpense(user1Id, exp.getId(),
                        new Expense(0, user1Id, "  ", new BigDecimal("10"), DEC_DATE, "Blank cat")));
        assertThrows(IllegalArgumentException.class,
                () -> expenseService.updateExpense(user1Id, exp.getId(),
                        new Expense(exp.getId() + 1, user1Id, "Food", new BigDecimal("150.00"), DEC_DATE, "Wrong ID")));
        assertThrows(UnauthorizedAccessException.class,
                () -> expenseService.updateExpense(user1Id, exp.getId(),
                        new Expense(exp.getId(), user2Id, "Food", new BigDecimal("150.00"), DEC_DATE, "Wrong user")));

        assertBigDecimalEquals("100.00", expenseDao.findById(exp.getId()).getAmount());
        assertBigDecimalEquals("100.00", budgetDao.findById(food.getId()).getSpentAmount());
    }

    @Test
    void updateExpense_negativeBudgetTotalAndRollbackAfterFirstAdjustment_rollsBackCompletely() throws Exception {
        // Case A: First budget adjustment ("Food" +400) succeeds, second ("Travel" -300 from 100) fails
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Budget travel = budgetService.createBudget(user1Id, "Travel", DEC_2026, new BigDecimal("1000.00"));
        Expense exp = new Expense(0, user1Id, "Travel", new BigDecimal("300.00"), DEC_DATE, "Original");
        expenseService.addExpense(exp);

        // Intentionally introduce inconsistent budget total (100.00 < 300.00)
        setBudgetSpentRaw(travel.getId(), new BigDecimal("100.00"));

        DataAccessException ex = assertThrows(DataAccessException.class,
                () -> expenseService.updateExpense(
                        user1Id,
                        exp.getId(),
                        new Expense(0, user1Id, "Food", new BigDecimal("400.00"), DEC_DATE, "Moved")));
        assertTrue(ex.getMessage().contains("Insufficient spent_amount"),
                "Expected insufficient spent_amount failure, got: " + ex.getMessage());

        // Verify complete rollback: expense unchanged, Food unchanged (0.00), Travel still 100.00
        Expense persisted = expenseDao.findById(exp.getId());
        assertEquals("Travel", persisted.getCategory());
        assertBigDecimalEquals("300.00", persisted.getAmount());
        assertEquals("Original", persisted.getNote());
        assertBigDecimalEquals("0.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertBigDecimalEquals("100.00", budgetDao.findById(travel.getId()).getSpentAmount());
    }

    @Test
    void updateExpense_sqlFailureAfterExpenseWrite_rollsBackExpenseAndBudget() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Expense exp = new Expense(0, user1Id, "Food", new BigDecimal("150.00"), DEC_DATE, "Before");
        expenseService.addExpense(exp);

        createFailingBudgetUpdateTrigger("trg_test_fail_budget_update");
        try {
            DataAccessException ex = assertThrows(DataAccessException.class,
                    () -> expenseService.updateExpense(
                            user1Id,
                            exp.getId(),
                            new Expense(0, user1Id, "Food", new BigDecimal("250.00"), DEC_DATE, "After")));
            assertNotNull(ex.getCause());
            assertTrue(ex.getCause() instanceof SQLException);
            assertEquals("45000", ((SQLException) ex.getCause()).getSQLState());

            Expense persisted = expenseDao.findById(exp.getId());
            assertBigDecimalEquals("150.00", persisted.getAmount());
            assertEquals("Before", persisted.getNote());
            assertBigDecimalEquals("150.00", budgetDao.findById(food.getId()).getSpentAmount());
        } finally {
            dropTriggerIfExists("trg_test_fail_budget_update");
        }
    }

    // --- Section B: Delete expense ---

    @Test
    void deleteExpense_withMatchingBudget_deletesAndDecrementsBudget() throws Exception {
        Budget travel = budgetService.createBudget(user1Id, "Travel", DEC_2026, new BigDecimal("2000.00"));
        Expense t1 = new Expense(0, user1Id, "Travel", new BigDecimal("200.00"), DEC_DATE, "Bus");
        Expense t2 = new Expense(0, user1Id, "Travel", new BigDecimal("350.25"), DEC_DATE, "Train");
        expenseService.addExpense(t1);
        expenseService.addExpense(t2);

        expenseService.deleteExpense(user1Id, t1.getId());

        assertNull(expenseDao.findById(t1.getId()));
        assertNotNull(expenseDao.findById(t2.getId()));
        assertBigDecimalEquals("350.25", budgetDao.findById(travel.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void deleteExpense_withoutMatchingBudget_deletesWithoutCreatingBudget() throws Exception {
        Expense exp = new Expense(0, user1Id, "Misc", new BigDecimal("85.00"), DEC_DATE, "Misc");
        expenseService.addExpense(exp);

        expenseService.deleteExpense(user1Id, exp.getId());

        assertNull(expenseDao.findById(exp.getId()));
        assertTrue(budgetDao.findByUserId(user1Id).isEmpty());
    }

    @Test
    void deleteExpense_nonexistentAndOtherUsersExpense_rejectedSafely() throws Exception {
        Budget u2Food = budgetService.createBudget(user2Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Expense u2Exp = new Expense(0, user2Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Keep");
        expenseService.addExpense(u2Exp);

        assertThrows(IllegalArgumentException.class, () -> expenseService.deleteExpense(0, u2Exp.getId()));
        assertThrows(IllegalArgumentException.class, () -> expenseService.deleteExpense(user1Id, 0));
        assertThrows(UnauthorizedAccessException.class, () -> expenseService.deleteExpense(user1Id, 999_999));
        assertThrows(UnauthorizedAccessException.class, () -> expenseService.deleteExpense(user1Id, u2Exp.getId()));

        assertNotNull(expenseDao.findById(u2Exp.getId()));
        assertBigDecimalEquals("300.00", budgetDao.findById(u2Food.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void deleteExpense_budgetFailureAfterDelete_rollsBackDeletionAndBudget() throws Exception {
        // Case 1: Insufficient stored spent_amount
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));
        Expense exp = new Expense(0, user1Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Dinner");
        expenseService.addExpense(exp);
        setBudgetSpentRaw(food.getId(), new BigDecimal("100.00"));

        DataAccessException negEx = assertThrows(DataAccessException.class,
                () -> expenseService.deleteExpense(user1Id, exp.getId()));
        assertTrue(negEx.getMessage().contains("Insufficient spent_amount"));
        assertNotNull(expenseDao.findById(exp.getId()), "Expense deletion must roll back");
        assertBigDecimalEquals("100.00", budgetDao.findById(food.getId()).getSpentAmount());

        // Case 2: Restore consistent spent_amount and force SQL error via trigger during budget update
        setBudgetSpentRaw(food.getId(), new BigDecimal("300.00"));
        createFailingBudgetUpdateTrigger("trg_test_fail_budget_update");
        try {
            DataAccessException sqlEx = assertThrows(DataAccessException.class,
                    () -> expenseService.deleteExpense(user1Id, exp.getId()));
            assertTrue(sqlEx.getCause() instanceof SQLException);
            assertEquals("45000", ((SQLException) sqlEx.getCause()).getSQLState());
            assertNotNull(expenseDao.findById(exp.getId()), "Expense deletion must roll back on SQL trigger error");
            assertBigDecimalEquals("300.00", budgetDao.findById(food.getId()).getSpentAmount());
        } finally {
            dropTriggerIfExists("trg_test_fail_budget_update");
        }
    }

    // --- Section C: Add expense regression ---

    @Test
    void addExpense_regression_validOverspendValidationAndRollback() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("1000.00"));

        Budget b1 = expenseService.addExpense(
                new Expense(0, user1Id, "Food", new BigDecimal("600.10"), DEC_DATE, "Part 1"));
        assertBigDecimalEquals("600.10", b1.getSpentAmount());
        assertFalse(b1.isExceeded());

        // Overspending must be recorded and flagged, not rejected
        Budget b2 = expenseService.addExpense(
                new Expense(0, user1Id, "Food", new BigDecimal("599.90"), DEC_DATE, "Part 2"));
        assertBigDecimalEquals("1200.00", b2.getSpentAmount());
        assertTrue(b2.isExceeded());
        assertBigDecimalEquals("1200.00", budgetDao.findById(food.getId()).getSpentAmount());

        // Validation rejection
        assertThrows(InvalidBudgetException.class,
                () -> expenseService.addExpense(
                        new Expense(0, user1Id, "Food", new BigDecimal("-10.00"), DEC_DATE, "Invalid")));

        // Simulated failure rollback
        int countBefore = expenseDao.findByUserId(user1Id).size();
        assertThrows(IllegalStateException.class,
                () -> expenseService.addExpense(
                        new Expense(0, user1Id, "Food", new BigDecimal("50.00"), DEC_DATE, "Rollback"), true));
        assertEquals(countBefore, expenseDao.findByUserId(user1Id).size());
        assertBigDecimalEquals("1200.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    // --- Section 5: Concurrency Testing ---

    @Test
    void concurrency_twoSimultaneousUpdatesSameExpense_serializedAndConsistent() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("5000.00"));
        Expense exp = new Expense(0, user1Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Initial");
        expenseService.addExpense(exp);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Expense> f1 = pool.submit(barrierTask(ready, start, () ->
                    expenseService.updateExpense(user1Id, exp.getId(),
                            new Expense(0, user1Id, "Food", new BigDecimal("450.00"), DEC_DATE, "U1"))));
            Future<Expense> f2 = pool.submit(barrierTask(ready, start, () ->
                    expenseService.updateExpense(user1Id, exp.getId(),
                            new Expense(0, user1Id, "Food", new BigDecimal("600.00"), DEC_DATE, "U2"))));

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            f1.get(15, TimeUnit.SECONDS);
            f2.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        Expense finalExp = expenseDao.findById(exp.getId());
        Budget finalBudget = budgetDao.findById(food.getId());
        assertTrue(finalExp.getAmount().compareTo(new BigDecimal("450.00")) == 0
                || finalExp.getAmount().compareTo(new BigDecimal("600.00")) == 0);
        assertEquals(0, finalExp.getAmount().compareTo(finalBudget.getSpentAmount()),
                "Budget spent_amount must equal the serialized final expense amount");
        assertZeroReconciliationMismatches();
    }

    @Test
    void concurrency_twoSimultaneousDeletesSameExpense_onlyOneSucceedsAndNoDoubleSubtract() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("5000.00"));
        Expense exp = new Expense(0, user1Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Initial");
        expenseService.addExpense(exp);

        AtomicInteger successes = new AtomicInteger();
        AtomicInteger unauthorized = new AtomicInteger();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Void> task = barrierTask(ready, start, () -> {
                try {
                    expenseService.deleteExpense(user1Id, exp.getId());
                    successes.incrementAndGet();
                } catch (UnauthorizedAccessException e) {
                    unauthorized.incrementAndGet();
                }
                return null;
            });
            Future<Void> f1 = pool.submit(task);
            Future<Void> f2 = pool.submit(task);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            f1.get(15, TimeUnit.SECONDS);
            f2.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, successes.get(), "Exactly one delete should succeed");
        assertEquals(1, unauthorized.get(), "Second concurrent delete must see missing row and fail");
        assertNull(expenseDao.findById(exp.getId()));
        assertBigDecimalEquals("0.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void concurrency_concurrentUpdateAndDeleteSameExpense_serializedWithZeroBudget() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("5000.00"));
        Expense exp = new Expense(0, user1Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Initial");
        expenseService.addExpense(exp);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<String> updateFuture = pool.submit(barrierTask(ready, start, () -> {
                try {
                    expenseService.updateExpense(user1Id, exp.getId(),
                            new Expense(0, user1Id, "Food", new BigDecimal("500.00"), DEC_DATE, "Race update"));
                    return "UPDATED";
                } catch (UnauthorizedAccessException e) {
                    return "UNAUTHORIZED";
                }
            }));
            Future<String> deleteFuture = pool.submit(barrierTask(ready, start, () -> {
                expenseService.deleteExpense(user1Id, exp.getId());
                return "DELETED";
            }));

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            String updateOutcome = updateFuture.get(15, TimeUnit.SECONDS);
            String deleteOutcome = deleteFuture.get(15, TimeUnit.SECONDS);
            assertEquals("DELETED", deleteOutcome);
            assertTrue("UPDATED".equals(updateOutcome) || "UNAUTHORIZED".equals(updateOutcome));
        } finally {
            pool.shutdownNow();
        }

        assertNull(expenseDao.findById(exp.getId()));
        assertBigDecimalEquals("0.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void concurrency_differentExpensesSameBudget_noLostUpdates() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("10000.00"));
        List<Expense> expenses = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Expense e = new Expense(0, user1Id, "Food", new BigDecimal("100.00"), DEC_DATE, "Item " + i);
            expenseService.addExpense(e);
            expenses.add(e);
        }

        CountDownLatch ready = new CountDownLatch(4);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<Expense>> futures = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                Expense target = expenses.get(i);
                BigDecimal newAmt = new BigDecimal("150.25").add(new BigDecimal(i * 10));
                futures.add(pool.submit(barrierTask(ready, start, () ->
                        expenseService.updateExpense(user1Id, target.getId(),
                                new Expense(0, user1Id, "Food", newAmt, DEC_DATE, "Updated")))));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            for (Future<Expense> f : futures) {
                f.get(15, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        // 150.25 + 160.25 + 170.25 + 180.25 = 661.00
        assertBigDecimalEquals("661.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void concurrency_oppositeDirectionBudgetMoves_noDeadlockAndExactTotals() throws Exception {
        Budget food = budgetService.createBudget(user1Id, "Food", DEC_2026, new BigDecimal("5000.00"));
        Budget travel = budgetService.createBudget(user1Id, "Travel", DEC_2026, new BigDecimal("5000.00"));

        Expense foodExp = new Expense(0, user1Id, "Food", new BigDecimal("300.00"), DEC_DATE, "Food->Travel");
        Expense travelExp = new Expense(0, user1Id, "Travel", new BigDecimal("200.00"), DEC_DATE, "Travel->Food");
        expenseService.addExpense(foodExp);
        expenseService.addExpense(travelExp);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 5; round++) {
                boolean even = (round % 2 == 0);
                String targetForFoodExp = even ? "Travel" : "Food";
                String targetForTravelExp = even ? "Food" : "Travel";

                CountDownLatch ready = new CountDownLatch(2);
                CountDownLatch start = new CountDownLatch(1);
                Future<Expense> f1 = pool.submit(barrierTask(ready, start, () ->
                        expenseService.updateExpense(user1Id, foodExp.getId(),
                                new Expense(0, user1Id, targetForFoodExp, new BigDecimal("300.00"), DEC_DATE, "Swap 1"))));
                Future<Expense> f2 = pool.submit(barrierTask(ready, start, () ->
                        expenseService.updateExpense(user1Id, travelExp.getId(),
                                new Expense(0, user1Id, targetForTravelExp, new BigDecimal("200.00"), DEC_DATE, "Swap 2"))));

                assertTrue(ready.await(5, TimeUnit.SECONDS));
                start.countDown();
                f1.get(15, TimeUnit.SECONDS);
                f2.get(15, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        // After 5 rounds (odd count), foodExp is in Travel (300) and travelExp is in Food (200)
        assertBigDecimalEquals("200.00", budgetDao.findById(food.getId()).getSpentAmount());
        assertBigDecimalEquals("300.00", budgetDao.findById(travel.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    @Test
    void concurrency_missingBudgetUpdateAndBudgetCreationRace_noDeadlockAndConsistentState() throws Exception {
        // Test A: concurrent updates when matching budgets do not exist
        Expense e1 = new Expense(0, user1Id, "UnbudgetedA", new BigDecimal("50.00"), DEC_DATE, "A");
        Expense e2 = new Expense(0, user1Id, "UnbudgetedB", new BigDecimal("75.00"), DEC_DATE, "B");
        expenseService.addExpense(e1);
        expenseService.addExpense(e2);

        CountDownLatch readyA = new CountDownLatch(2);
        CountDownLatch startA = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Expense> fa1 = pool.submit(barrierTask(readyA, startA, () ->
                    expenseService.updateExpense(user1Id, e1.getId(),
                            new Expense(0, user1Id, "UnbudgetedB", new BigDecimal("60.00"), DEC_DATE, "A->B"))));
            Future<Expense> fa2 = pool.submit(barrierTask(readyA, startA, () ->
                    expenseService.updateExpense(user1Id, e2.getId(),
                            new Expense(0, user1Id, "UnbudgetedA", new BigDecimal("80.00"), DEC_DATE, "B->A"))));
            assertTrue(readyA.await(5, TimeUnit.SECONDS));
            startA.countDown();
            fa1.get(15, TimeUnit.SECONDS);
            fa2.get(15, TimeUnit.SECONDS);

            assertTrue(budgetDao.findByUserId(user1Id).isEmpty());

            // Test B: update targeting a missing key racing with BudgetService.createBudget() across multiple rounds
            for (int round = 0; round < 5; round++) {
                String diningCategory = "Dining" + round;
                Expense target = new Expense(0, user1Id, "UnbudgetedSrc" + round,
                        new BigDecimal("100.00"), DEC_DATE, "Src " + round);
                expenseService.addExpense(target);

                CountDownLatch readyB = new CountDownLatch(2);
                CountDownLatch startB = new CountDownLatch(1);
                Future<Expense> updateFuture = pool.submit(barrierTask(readyB, startB, () ->
                        expenseService.updateExpense(user1Id, target.getId(),
                                new Expense(0, user1Id, diningCategory, new BigDecimal("120.00"), DEC_DATE, "To " + diningCategory))));
                Future<Budget> createFuture = pool.submit(barrierTask(readyB, startB, () ->
                        budgetService.createBudget(user1Id, diningCategory, DEC_2026, new BigDecimal("1000.00"))));

                assertTrue(readyB.await(5, TimeUnit.SECONDS));
                startB.countDown();
                updateFuture.get(15, TimeUnit.SECONDS);
                Budget created = createFuture.get(15, TimeUnit.SECONDS);

                Expense persistedTarget = expenseDao.findById(target.getId());
                assertNotNull(persistedTarget);
                assertEquals(diningCategory, persistedTarget.getCategory());
                assertEquals(DEC_DATE, persistedTarget.getExpenseDate());
                assertBigDecimalEquals("120.00", persistedTarget.getAmount());

                Budget persistedDining = budgetDao.findById(created.getId());
                assertNotNull(persistedDining);
                assertBigDecimalEquals("120.00", persistedDining.getSpentAmount());
            }
            assertZeroReconciliationMismatches();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void createBudget_whenMatchingExpensesAlreadyExist_initializesSpentAmountFromExpenses() throws Exception {
        Expense e1 = new Expense(0, user1Id, "Utilities", new BigDecimal("125.50"), DEC_DATE, "Water");
        Expense e2 = new Expense(0, user1Id, "Utilities", new BigDecimal("74.50"), DEC_DATE, "Gas");
        Expense otherMonth = new Expense(0, user1Id, "Utilities", new BigDecimal("90.00"), JAN_DATE, "Jan Gas");
        Expense otherUser = new Expense(0, user2Id, "Utilities", new BigDecimal("300.00"), DEC_DATE, "U2 Gas");
        expenseService.addExpense(e1);
        expenseService.addExpense(e2);
        expenseService.addExpense(otherMonth);
        expenseService.addExpense(otherUser);

        assertNull(findBudgetByKey(user1Id, "Utilities", DEC_2026));

        Budget created = budgetService.createBudget(user1Id, "Utilities", DEC_2026, new BigDecimal("500.00"));
        assertBigDecimalEquals("200.00", created.getSpentAmount());
        assertBigDecimalEquals("200.00", budgetDao.findById(created.getId()).getSpentAmount());

        // Duplicate budget creation must still be rejected cleanly without altering spent_amount
        assertThrows(InvalidBudgetException.class,
                () -> budgetService.createBudget(user1Id, "Utilities", DEC_2026, new BigDecimal("800.00")));
        assertBigDecimalEquals("200.00", budgetDao.findById(created.getId()).getSpentAmount());
        assertZeroReconciliationMismatches();
    }

    // --- Helpers ---

    private <T> Callable<T> barrierTask(CountDownLatch ready, CountDownLatch start, Callable<T> work) {
        return () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Barrier start timeout");
            }
            return work.call();
        };
    }

    private Budget findBudgetByKey(int userId, String category, String month) throws SQLException {
        try (Connection conn = DBConnectionUtil.getConnection()) {
            return budgetDao.findByUserCategoryMonth(conn, userId, category, month);
        }
    }

    private void setBudgetSpentRaw(int budgetId, BigDecimal amount) throws SQLException {
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE budgets SET spent_amount = ? WHERE id = ?")) {
            ps.setBigDecimal(1, amount);
            ps.setInt(2, budgetId);
            assertEquals(1, ps.executeUpdate());
        }
    }

    private void createFailingBudgetUpdateTrigger(String triggerName) throws SQLException {
        dropTriggerIfExists(triggerName);
        String sql = "CREATE TRIGGER " + triggerName + " BEFORE UPDATE ON budgets FOR EACH ROW "
                + "SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Simulated budget update failure'";
        try (Connection conn = DBConnectionUtil.getConnection();
             Statement st = conn.createStatement()) {
            st.execute(sql);
        }
    }

    private void dropTriggerIfExists(String triggerName) throws SQLException {
        try (Connection conn = DBConnectionUtil.getConnection();
             Statement st = conn.createStatement()) {
            st.execute("DROP TRIGGER IF EXISTS " + triggerName);
        }
    }

    private void assertZeroReconciliationMismatches() throws SQLException {
        String sql = """
                SELECT
                    b.id AS budget_id,
                    b.user_id,
                    b.category,
                    b.month,
                    b.spent_amount AS stored_spent,
                    COALESCE(SUM(e.amount), 0) AS calculated_spent
                FROM budgets b
                LEFT JOIN expenses e
                    ON e.user_id = b.user_id
                   AND e.category = b.category
                   AND DATE_FORMAT(e.expense_date, '%Y-%m') = b.month
                GROUP BY
                    b.id,
                    b.user_id,
                    b.category,
                    b.month,
                    b.spent_amount
                HAVING b.spent_amount <> COALESCE(SUM(e.amount), 0)
                """;
        try (Connection conn = DBConnectionUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            assertFalse(rs.next(), "Expected 0 mismatched budget rows in reconciliation query");
        }
    }

    private void assertBigDecimalEquals(String expected, BigDecimal actual) {
        assertNotNull(actual);
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "Expected " + expected + " but was " + actual);
    }
}
