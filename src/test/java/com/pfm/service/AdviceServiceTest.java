package com.pfm.service;

import com.pfm.dao.AdviceDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.Advice;
import com.pfm.model.AppUser;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Role;
import com.pfm.model.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdviceServiceTest {

    private final AdviceDao adviceDao = new AdviceDao();
    private final UserDao userDao = new UserDao();
    private final AdviceService adviceService = new AdviceService(adviceDao, userDao);

    private final FinancialAdvisor validAdvisor =
            new FinancialAdvisor(1, "Advisor", "adv@pfm-test.local", "hash");
    private final User validUser =
            new User(2, "User", "user@pfm-test.local", "hash");
    private final Admin validAdmin =
            new Admin(3, "Admin", "admin@pfm-test.local", "hash");

    @Test
    void createUpdateDelete_unauthorizedRoles_rejected() {
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.createAdvice(null, 2, "Save more"));
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.createAdvice(validUser, 2, "Save more"));
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.createAdvice(validAdmin, 2, "Save more"));

        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.updateAdvice(null, 1, "Updated"));
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.updateAdvice(validUser, 1, "Updated"));
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.updateAdvice(validAdmin, 1, "Updated"));

        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.deleteAdvice(null, 1));
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.deleteAdvice(validUser, 1));
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.deleteAdvice(validAdmin, 1));

        AppUser advisorWithoutGivePermission = new AppUser(1, "Restricted", "r@pfm.local", "h", Role.ADVISOR) {
            @Override public String getDashboardSummary() { return ""; }
            @Override public List<String> getPermissions() { return List.of("VIEW_ADVICE_HISTORY"); }
        };
        assertThrows(UnauthorizedAccessException.class,
                () -> adviceService.createAdvice(advisorWithoutGivePermission, 2, "Save more"));
    }

    @Test
    void retrieveAdvice_unauthorizedRoles_rejected() {
        assertThrows(UnauthorizedAccessException.class, () -> adviceService.getAdviceForUser(null));
        assertThrows(UnauthorizedAccessException.class, () -> adviceService.getAdviceForUser(validAdvisor));
        assertThrows(UnauthorizedAccessException.class, () -> adviceService.getAdviceForUser(validAdmin));

        assertThrows(UnauthorizedAccessException.class, () -> adviceService.getAdviceByIdForUser(null, 1));
        assertThrows(UnauthorizedAccessException.class, () -> adviceService.getAdviceByIdForUser(validAdvisor, 1));
        assertThrows(UnauthorizedAccessException.class, () -> adviceService.getAdviceByIdForUser(validAdmin, 1));

        assertThrows(UnauthorizedAccessException.class, () -> adviceService.getAdviceByAdvisor(null));
        assertThrows(UnauthorizedAccessException.class, () -> adviceService.getAdviceByAdvisor(validUser));
        assertThrows(UnauthorizedAccessException.class, () -> adviceService.getAdviceByAdvisor(validAdmin));
    }

    @Test
    void invalidIdsAndMessages_rejected() {
        FinancialAdvisor invalidIdAdvisor = new FinancialAdvisor(0, "Bad", "bad@pfm-test.local", "hash");
        User invalidIdUser = new User(-1, "BadUser", "badu@pfm-test.local", "hash");

        assertThrows(IllegalArgumentException.class,
                () -> adviceService.createAdvice(invalidIdAdvisor, 2, "Valid"));
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.createAdvice(validAdvisor, 0, "Valid"));
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.createAdvice(validAdvisor, -5, "Valid"));

        assertThrows(IllegalArgumentException.class,
                () -> adviceService.createAdvice(validAdvisor, 2, null));
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.createAdvice(validAdvisor, 2, "   "));
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.createAdvice(validAdvisor, 2, "a".repeat(Advice.MAX_MESSAGE_LENGTH + 1)));

        assertThrows(IllegalArgumentException.class,
                () -> adviceService.updateAdvice(validAdvisor, 0, "Valid"));
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.updateAdvice(validAdvisor, 1, null));
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.updateAdvice(validAdvisor, 1, "  "));
        assertThrows(IllegalArgumentException.class,
                () -> adviceService.deleteAdvice(validAdvisor, 0));

        assertThrows(IllegalArgumentException.class, () -> adviceService.getAdviceForUser(invalidIdUser));
        assertThrows(IllegalArgumentException.class, () -> adviceService.getAdviceByIdForUser(validUser, 0));
    }

    @Test
    void adviceModelAndDao_validationAndNullGuards_enforced() {
        assertThrows(IllegalArgumentException.class, () -> new Advice(0, 1, 2, null));
        assertThrows(IllegalArgumentException.class, () -> new Advice(0, 1, 2, "  "));
        assertThrows(IllegalArgumentException.class,
                () -> new Advice(0, 1, 2, "x".repeat(Advice.MAX_MESSAGE_LENGTH + 1)));

        Advice advice = new Advice(0, 1, 2, "  Cut dining out  ");
        assertEquals("Cut dining out", advice.getMessage());
        assertThrows(IllegalArgumentException.class, () -> advice.setMessage(""));

        Connection stubConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> null);

        assertThrows(IllegalArgumentException.class, () -> adviceDao.save(null));
        assertThrows(IllegalArgumentException.class, () -> adviceDao.save(null, advice));
        assertThrows(IllegalArgumentException.class, () -> adviceDao.save(stubConn, null));
        assertThrows(IllegalArgumentException.class, () -> adviceDao.findByIdAndUserId(null, 1, 2));
        assertThrows(IllegalArgumentException.class, () -> adviceDao.findByIdAndAdvisorId(null, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> adviceDao.updateByIdAndAdvisorId(null, 1, 1, "msg"));
        assertThrows(IllegalArgumentException.class, () -> adviceDao.updateByIdAndAdvisorId(stubConn, 1, 1, " "));
        assertThrows(IllegalArgumentException.class, () -> adviceDao.deleteByIdAndAdvisorId(null, 1, 1));
    }
}
