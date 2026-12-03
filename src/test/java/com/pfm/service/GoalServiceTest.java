package com.pfm.service;

import com.pfm.dao.GoalDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Goal;
import com.pfm.model.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class GoalServiceTest {

    private final GoalService goalService = new GoalService(new GoalDao());
    private final User validUser = new User(10, "Goal User", "goaluser@pfm-test.local", "hash");

    @Test
    void createGoal_unauthorizedOrInvalidInputs_rejected() {
        LocalDate future = LocalDate.now().plusMonths(3);
        Admin admin = new Admin(1, "Admin", "admin@pfm-test.local", "hash");
        FinancialAdvisor advisor = new FinancialAdvisor(2, "Advisor", "adv@pfm-test.local", "hash");

        assertThrows(UnauthorizedAccessException.class,
                () -> goalService.createGoal(null, "Laptop", null, new BigDecimal("1000.00"), future));
        assertThrows(UnauthorizedAccessException.class,
                () -> goalService.createGoal(admin, "Laptop", null, new BigDecimal("1000.00"), future));
        assertThrows(UnauthorizedAccessException.class,
                () -> goalService.createGoal(advisor, "Laptop", null, new BigDecimal("1000.00"), future));

        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, null, null, new BigDecimal("1000.00"), future));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, "   ", null, new BigDecimal("1000.00"), future));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, "a".repeat(101), null, new BigDecimal("1000.00"), future));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, "Laptop", "d".repeat(256), new BigDecimal("1000.00"), future));

        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, "Laptop", null, null, future));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, "Laptop", null, BigDecimal.ZERO, future));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, "Laptop", null, new BigDecimal("-50.00"), future));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, "Laptop", null, new BigDecimal("100.123"), future));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, "Laptop", null, new BigDecimal("10000000000.00"), future));

        assertThrows(IllegalArgumentException.class,
                () -> goalService.createGoal(validUser, "Laptop", null, new BigDecimal("1000.00"),
                        LocalDate.now().minusDays(1)));
    }

    @Test
    void addSavings_invalidContributionAmounts_rejected() {
        assertThrows(IllegalArgumentException.class,
                () -> goalService.addSavings(validUser, 1, null));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.addSavings(validUser, 1, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.addSavings(validUser, 1, new BigDecimal("-10.00")));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.addSavings(validUser, 1, new BigDecimal("10.123")));
        assertThrows(IllegalArgumentException.class,
                () -> goalService.addSavings(validUser, 1, new BigDecimal("10000000000.00")));
    }

    @Test
    void calculateProgressAndRemaining_variousBalances_exactBigDecimalAndHalfUpRounding() {
        Goal zeroProgress = new Goal(1, 10, "Laptop", null, new BigDecimal("80000.00"), null);
        assertEquals(new BigDecimal("80000.00"), goalService.calculateRemainingAmount(zeroProgress));
        assertEquals(new BigDecimal("0.00"), goalService.calculateProgress(zeroProgress));

        zeroProgress.setSavedAmount(new BigDecimal("20000.00"));
        assertEquals(new BigDecimal("60000.00"), goalService.calculateRemainingAmount(zeroProgress));
        assertEquals(new BigDecimal("25.00"), goalService.calculateProgress(zeroProgress));

        zeroProgress.setSavedAmount(new BigDecimal("80000.00"));
        assertEquals(new BigDecimal("0.00"), goalService.calculateRemainingAmount(zeroProgress));
        assertEquals(new BigDecimal("100.00"), goalService.calculateProgress(zeroProgress));

        Goal thirdGoal = new Goal(2, 10, "Emergency", null, new BigDecimal("3.00"), null);
        thirdGoal.setSavedAmount(new BigDecimal("1.00"));
        assertEquals(new BigDecimal("2.00"), goalService.calculateRemainingAmount(thirdGoal));
        assertEquals(new BigDecimal("33.33"), goalService.calculateProgress(thirdGoal));

        thirdGoal.setSavedAmount(new BigDecimal("2.00"));
        assertEquals(new BigDecimal("1.00"), goalService.calculateRemainingAmount(thirdGoal));
        assertEquals(new BigDecimal("66.67"), goalService.calculateProgress(thirdGoal));
    }

    @Test
    void calculateProgressAndRemaining_nullGoal_rejected() {
        assertThrows(IllegalArgumentException.class, () -> goalService.calculateRemainingAmount(null));
        assertThrows(IllegalArgumentException.class, () -> goalService.calculateProgress(null));
    }
}
