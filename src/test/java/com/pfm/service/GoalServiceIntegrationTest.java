package com.pfm.service;

import com.pfm.dao.GoalDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Goal;
import com.pfm.model.GoalStatus;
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

class GoalServiceIntegrationTest {

    private final UserDao userDao = new UserDao();
    private final GoalDao goalDao = new GoalDao();
    private final GoalService goalService = new GoalService(goalDao);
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
        user1 = new User(0, "Goal Owner 1", "g1_" + suffix + "@pfm-test.local", "hash");
        user2 = new User(0, "Goal Owner 2", "g2_" + suffix + "@pfm-test.local", "hash");
        advisor = new FinancialAdvisor(0, "Goal Advisor", "gadv_" + suffix + "@pfm-test.local", "hash");
        admin = new Admin(0, "Goal Admin", "gadm_" + suffix + "@pfm-test.local", "hash");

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
    void createAndRetrieveGoal_validInputsAndOwnershipIsolation() {
        LocalDate deadline = LocalDate.of(2027, 6, 30);
        Goal created = goalService.createGoal(
                user1, "  Buy a Laptop  ", "  Work laptop  ", new BigDecimal("80000.00"), deadline);

        assertTrue(created.getId() > 0);
        assertEquals(user1.getId(), created.getUserId());
        assertEquals("Buy a Laptop", created.getGoalName());
        assertEquals("Work laptop", created.getDescription());
        assertEquals(new BigDecimal("80000.00"), created.getTargetAmount());
        assertEquals(new BigDecimal("0.00"), created.getSavedAmount());
        assertEquals(deadline, created.getDeadline());
        assertEquals(GoalStatus.ACTIVE, created.getStatus());
        assertNotNull(created.getCreatedAt());
        assertNotNull(created.getUpdatedAt());

        Goal retrieved = goalService.getGoalById(user1, created.getId());
        assertEquals(created.getId(), retrieved.getId());
        assertEquals("Buy a Laptop", retrieved.getGoalName());

        Goal second = goalService.createGoal(user2, "Emergency Fund", null, new BigDecimal("50000.00"), null);
        List<Goal> user1Goals = goalService.getGoalsByUser(user1);
        assertEquals(1, user1Goals.size());
        assertEquals(created.getId(), user1Goals.get(0).getId());
        assertTrue(user1Goals.stream().noneMatch(g -> g.getId() == second.getId()));

        assertThrows(UnauthorizedAccessException.class, () -> goalService.getGoalById(user2, created.getId()));
        assertThrows(UnauthorizedAccessException.class, () -> goalService.getGoalById(user1, 999_999_999));
        assertThrows(UnauthorizedAccessException.class, () -> goalService.getGoalById(advisor, created.getId()));
        assertThrows(UnauthorizedAccessException.class, () -> goalService.getGoalsByUser(advisor));
        assertThrows(UnauthorizedAccessException.class, () -> goalService.getGoalById(admin, created.getId()));
    }

    @Test
    void updateGoal_validAndCompletedReopeningAndValidationRules() {
        LocalDate deadline = LocalDate.now().plusMonths(6);
        Goal created = goalService.createGoal(user1, "Trip", "Summer trip", new BigDecimal("1000.00"), deadline);
        int goalId = created.getId();
        goalService.addSavings(user1, goalId, new BigDecimal("600.00"));

        assertThrows(IllegalArgumentException.class, () -> goalService.updateGoal(
                user1, goalId, "Trip", "Summer trip", new BigDecimal("599.99"), deadline));
        assertThrows(IllegalArgumentException.class, () -> goalService.updateGoal(
                user1, goalId, "Trip", "Summer trip", new BigDecimal("700.123"), deadline));
        assertThrows(IllegalArgumentException.class, () -> goalService.updateGoal(
                user1, goalId, "Trip", "Summer trip", new BigDecimal("700.00"),
                LocalDate.now().minusDays(1)));
        assertThrows(UnauthorizedAccessException.class, () -> goalService.updateGoal(
                user2, goalId, "Hijacked", null, new BigDecimal("1000.00"), deadline));
        assertThrows(UnauthorizedAccessException.class, () -> goalService.updateGoal(
                user1, 999_999_999, "Missing", null, new BigDecimal("1000.00"), deadline));

        // Complete the goal by lowering target down to exact saved amount
        Goal completed = goalService.updateGoal(
                user1, goalId, "Short Trip", "Updated note", new BigDecimal("600.00"), deadline.plusMonths(1));
        assertEquals("Short Trip", completed.getGoalName());
        assertEquals(new BigDecimal("600.00"), completed.getSavedAmount());
        assertEquals(GoalStatus.COMPLETED, completed.getStatus());

        // Increasing target above saved amount must reopen the goal to ACTIVE
        Goal reopened = goalService.updateGoal(
                user1, goalId, "Extended Trip", "Bigger plan", new BigDecimal("900.00"), deadline.plusMonths(2));
        assertEquals(GoalStatus.ACTIVE, reopened.getStatus());
        assertEquals(new BigDecimal("600.00"), reopened.getSavedAmount());
        assertEquals(new BigDecimal("300.00"), goalService.calculateRemainingAmount(reopened));
    }

    @Test
    void addSavings_partialCompletionExcessCompletedAndUnauthorized() {
        Goal goal = goalService.createGoal(user1, "Bike", null, new BigDecimal("1000.00"), null);

        Goal afterFirst = goalService.addSavings(user1, goal.getId(), new BigDecimal("400.00"));
        assertEquals(new BigDecimal("400.00"), afterFirst.getSavedAmount());
        assertEquals(GoalStatus.ACTIVE, afterFirst.getStatus());
        assertEquals(new BigDecimal("40.00"), goalService.calculateProgress(afterFirst));

        // Exceeds remaining 600.00 -> rejected, balance unchanged
        assertThrows(IllegalArgumentException.class,
                () -> goalService.addSavings(user1, goal.getId(), new BigDecimal("600.01")));
        assertEquals(new BigDecimal("400.00"), goalService.getGoalById(user1, goal.getId()).getSavedAmount());

        // Unauthorized & missing goal checks
        assertThrows(UnauthorizedAccessException.class,
                () -> goalService.addSavings(user2, goal.getId(), new BigDecimal("100.00")));
        assertThrows(UnauthorizedAccessException.class,
                () -> goalService.addSavings(advisor, goal.getId(), new BigDecimal("100.00")));
        assertThrows(UnauthorizedAccessException.class,
                () -> goalService.addSavings(user1, 999_999_999, new BigDecimal("100.00")));

        // Exact remaining contribution -> COMPLETED
        Goal completed = goalService.addSavings(user1, goal.getId(), new BigDecimal("600.00"));
        assertEquals(new BigDecimal("1000.00"), completed.getSavedAmount());
        assertEquals(GoalStatus.COMPLETED, completed.getStatus());
        assertEquals(new BigDecimal("0.00"), goalService.calculateRemainingAmount(completed));
        assertEquals(new BigDecimal("100.00"), goalService.calculateProgress(completed));

        // Contribution to completed goal rejected
        assertThrows(IllegalStateException.class,
                () -> goalService.addSavings(user1, goal.getId(), new BigDecimal("1.00")));
        assertEquals(new BigDecimal("1000.00"), goalService.getGoalById(user1, goal.getId()).getSavedAmount());
    }

    @Test
    void addSavings_simulatedFailure_rollsBackCleanly() {
        Goal goal = goalService.createGoal(user1, "Rollback Goal", null, new BigDecimal("500.00"), null);

        assertThrows(IllegalStateException.class,
                () -> goalService.addSavings(user1, goal.getId(), new BigDecimal("250.00"), true));

        Goal unchanged = goalService.getGoalById(user1, goal.getId());
        assertEquals(new BigDecimal("0.00"), unchanged.getSavedAmount());
        assertEquals(GoalStatus.ACTIVE, unchanged.getStatus());
    }

    @Test
    void addSavings_concurrentContributions_neverExceedTarget() throws Exception {
        Goal goal = goalService.createGoal(user1, "Concurrent Goal", null, new BigDecimal("1000.00"), null);
        int threads = 8;
        BigDecimal contribution = new BigDecimal("200.00");

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger rejections = new AtomicInteger();

        try {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                tasks.add(() -> {
                    startGate.await();
                    try {
                        goalService.addSavings(user1, goal.getId(), contribution);
                        successes.incrementAndGet();
                    } catch (IllegalArgumentException | IllegalStateException e) {
                        rejections.incrementAndGet();
                    }
                    return null;
                });
            }

            List<Future<Void>> futures = new ArrayList<>();
            for (Callable<Void> task : tasks) {
                futures.add(pool.submit(task));
            }
            startGate.countDown();
            for (Future<Void> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        Goal finalGoal = goalService.getGoalById(user1, goal.getId());
        assertEquals(5, successes.get());
        assertEquals(3, rejections.get());
        assertEquals(new BigDecimal("1000.00"), finalGoal.getSavedAmount());
        assertEquals(GoalStatus.COMPLETED, finalGoal.getStatus());
    }

    @Test
    void updateGoal_unchangedPastDeadlineAllowsMetadataUpdate_changedPastDeadlineRejected() {
        LocalDate historicalDeadline = LocalDate.now().minusDays(10);
        Goal historicalGoal = new Goal(
                0, user1.getId(), "Old Laptop", "Original note", new BigDecimal("1000.00"), historicalDeadline);
        goalDao.save(historicalGoal);
        int goalId = historicalGoal.getId();

        // Keeping the unchanged historical deadline allows updating name, description, and target
        Goal updatedMetadata = goalService.updateGoal(
                user1, goalId, "Renamed Laptop", "Updated note", new BigDecimal("1200.00"), historicalDeadline);
        assertEquals("Renamed Laptop", updatedMetadata.getGoalName());
        assertEquals("Updated note", updatedMetadata.getDescription());
        assertEquals(new BigDecimal("1200.00"), updatedMetadata.getTargetAmount());
        assertEquals(historicalDeadline, updatedMetadata.getDeadline());

        // Changing deadline to a different past date must be rejected without modifying the row
        LocalDate differentPastDate = LocalDate.now().minusDays(5);
        assertThrows(IllegalArgumentException.class, () -> goalService.updateGoal(
                user1, goalId, "Should Fail", "Should not save", new BigDecimal("1300.00"), differentPastDate));
        Goal afterRejected = goalService.getGoalById(user1, goalId);
        assertEquals("Renamed Laptop", afterRejected.getGoalName());
        assertEquals(historicalDeadline, afterRejected.getDeadline());

        // Changing a null/future deadline to a past date must also be rejected
        Goal futureGoal = goalService.createGoal(
                user1, "Future Goal", null, new BigDecimal("500.00"), LocalDate.now().plusDays(10));
        assertThrows(IllegalArgumentException.class, () -> goalService.updateGoal(
                user1, futureGoal.getId(), "Future Goal", null, new BigDecimal("500.00"), differentPastDate));

        // Extending historical deadline to a future date or clearing it to null succeeds
        LocalDate newFuture = LocalDate.now().plusDays(30);
        Goal extended = goalService.updateGoal(
                user1, goalId, "Renamed Laptop", "Extended", new BigDecimal("1200.00"), newFuture);
        assertEquals(newFuture, extended.getDeadline());

        Goal cleared = goalService.updateGoal(
                user1, goalId, "Renamed Laptop", "No deadline", new BigDecimal("1200.00"), null);
        assertNull(cleared.getDeadline());
    }

    @Test
    void addSavings_daoComputesStatusInSqlDirectly() throws SQLException {
        Goal created = goalService.createGoal(user1, "SQL Status Goal", null, new BigDecimal("500.00"), null);

        try (Connection conn = DBConnectionUtil.getConnection()) {
            conn.setAutoCommit(false);
            int partialRows = goalDao.addSavings(conn, created.getId(), user1.getId(), new BigDecimal("200.00"));
            assertEquals(1, partialRows);
            conn.commit();

            Goal partial = goalDao.findByIdAndUserId(created.getId(), user1.getId());
            assertEquals(new BigDecimal("200.00"), partial.getSavedAmount());
            assertEquals(GoalStatus.ACTIVE, partial.getStatus());

            int completeRows = goalDao.addSavings(conn, created.getId(), user1.getId(), new BigDecimal("300.00"));
            assertEquals(1, completeRows);
            conn.commit();

            Goal completed = goalDao.findByIdAndUserId(created.getId(), user1.getId());
            assertEquals(new BigDecimal("500.00"), completed.getSavedAmount());
            assertEquals(GoalStatus.COMPLETED, completed.getStatus());

            // Subsequent contribution to SQL-completed goal affects 0 rows
            int extraRows = goalDao.addSavings(conn, created.getId(), user1.getId(), new BigDecimal("10.00"));
            assertEquals(0, extraRows);
            conn.commit();
        }
    }

    @Test
    void createGoal_simulatedFailure_rollsBackCleanly() {
        assertThrows(IllegalStateException.class, () -> goalService.createGoal(
                user1, "Rolled Back Goal", "Must not persist", new BigDecimal("750.00"), null, true));

        assertTrue(goalService.getGoalsByUser(user1).isEmpty());
    }

    @Test
    void goalDao_unscopedMethods_blockedEvenForPersistedGoals() {
        Goal created = goalService.createGoal(user1, "Protected Goal", null, new BigDecimal("300.00"), null);

        assertThrows(UnsupportedOperationException.class, () -> goalDao.findById(created.getId()));
        assertThrows(UnsupportedOperationException.class, () -> goalDao.findAll());
        assertThrows(UnsupportedOperationException.class, () -> goalDao.update(created));
        assertThrows(UnsupportedOperationException.class, () -> goalDao.delete(created.getId()));

        // Verify persisted goal remains intact
        Goal stillPresent = goalService.getGoalById(user1, created.getId());
        assertEquals("Protected Goal", stillPresent.getGoalName());
    }
}
