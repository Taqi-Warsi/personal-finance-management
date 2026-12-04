package com.pfm.service;

import com.pfm.dao.InteractionDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Interaction;
import com.pfm.model.Role;
import com.pfm.model.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InteractionServiceTest {

    private final InteractionDao interactionDao = new InteractionDao();
    private final UserDao userDao = new UserDao();
    private final InteractionService interactionService = new InteractionService(interactionDao, userDao);

    private final FinancialAdvisor validAdvisor =
            new FinancialAdvisor(1, "Advisor", "adv@pfm-test.local", "hash");
    private final User validUser =
            new User(2, "User", "user@pfm-test.local", "hash");
    private final Admin validAdmin =
            new Admin(3, "Admin", "admin@pfm-test.local", "hash");

    @Test
    void sendMessage_unauthorizedRolesOrMissingPermission_rejected() {
        // User has no messaging permission; Admin cannot send advisor messages
        assertThrows(UnauthorizedAccessException.class,
                () -> interactionService.sendMessage(null, 2, "Hello"));
        assertThrows(UnauthorizedAccessException.class,
                () -> interactionService.sendMessage(validUser, 2, "Hello"));
        assertThrows(UnauthorizedAccessException.class,
                () -> interactionService.sendMessage(validAdmin, 2, "Hello"));
        assertFalse(validUser.getPermissions().contains("MESSAGE_USERS"));

        AppUser advisorWithoutMessagePermission = new AppUser(1, "Restricted", "r@pfm.local", "h", Role.ADVISOR) {
            @Override public String getDashboardSummary() { return ""; }
            @Override public List<String> getPermissions() { return List.of("GIVE_ADVICE"); }
        };
        assertThrows(UnauthorizedAccessException.class,
                () -> interactionService.sendMessage(advisorWithoutMessagePermission, 2, "Hello"));
    }

    @Test
    void retrieveInteractions_unauthorizedRoles_rejected() {
        assertThrows(UnauthorizedAccessException.class, () -> interactionService.getAdvisorInteractions(null));
        assertThrows(UnauthorizedAccessException.class, () -> interactionService.getAdvisorInteractions(validUser));
        assertThrows(UnauthorizedAccessException.class, () -> interactionService.getAdvisorInteractions(validAdmin));

        assertThrows(UnauthorizedAccessException.class, () -> interactionService.getUserInteractions(null));
        assertThrows(UnauthorizedAccessException.class, () -> interactionService.getUserInteractions(validAdvisor));
        assertThrows(UnauthorizedAccessException.class, () -> interactionService.getUserInteractions(validAdmin));

        assertThrows(UnauthorizedAccessException.class, () -> interactionService.getConversation(null, 2));
        assertThrows(UnauthorizedAccessException.class, () -> interactionService.getConversation(validAdmin, 2));
    }

    @Test
    void invalidIdsAndMessages_rejected() {
        FinancialAdvisor invalidIdAdvisor = new FinancialAdvisor(0, "Bad", "bad@pfm.local", "hash");
        User invalidIdUser = new User(-1, "BadUser", "badu@pfm.local", "hash");

        assertThrows(IllegalArgumentException.class,
                () -> interactionService.sendMessage(invalidIdAdvisor, 2, "Hi"));
        assertThrows(IllegalArgumentException.class,
                () -> interactionService.sendMessage(validAdvisor, 0, "Hi"));
        assertThrows(IllegalArgumentException.class,
                () -> interactionService.sendMessage(validAdvisor, -4, "Hi"));

        assertThrows(IllegalArgumentException.class,
                () -> interactionService.sendMessage(validAdvisor, 2, null));
        assertThrows(IllegalArgumentException.class,
                () -> interactionService.sendMessage(validAdvisor, 2, "   "));
        assertThrows(IllegalArgumentException.class,
                () -> interactionService.sendMessage(validAdvisor, 2, "m".repeat(Interaction.MAX_MESSAGE_LENGTH + 1)));

        assertThrows(IllegalArgumentException.class, () -> interactionService.getUserInteractions(invalidIdUser));
        assertThrows(IllegalArgumentException.class, () -> interactionService.getConversation(validAdvisor, 0));
        assertThrows(IllegalArgumentException.class, () -> interactionService.getConversation(validUser, -1));
    }

    @Test
    void interactionModelAndDao_validationAndNullGuards_enforced() {
        assertThrows(IllegalArgumentException.class, () -> new Interaction(0, 1, 2, null));
        assertThrows(IllegalArgumentException.class, () -> new Interaction(0, 1, 2, " "));
        assertThrows(IllegalArgumentException.class,
                () -> new Interaction(0, 1, 2, "x".repeat(Interaction.MAX_MESSAGE_LENGTH + 1)));

        Interaction interaction = new Interaction(0, 1, 2, "  Schedule review  ");
        assertEquals("Schedule review", interaction.getMessage());
        assertThrows(IllegalArgumentException.class, () -> interaction.setMessage(null));

        Connection stubConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> null);

        assertThrows(IllegalArgumentException.class, () -> interactionDao.save(null));
        assertThrows(IllegalArgumentException.class, () -> interactionDao.save(null, interaction));
        assertThrows(IllegalArgumentException.class, () -> interactionDao.save(stubConn, null));
        assertThrows(IllegalArgumentException.class, () -> interactionDao.findByIdAndAdvisorId(null, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> interactionDao.findByUserId(null, 2));
        assertThrows(IllegalArgumentException.class, () -> interactionDao.findByAdvisorId(null, 1));
        assertThrows(IllegalArgumentException.class, () -> interactionDao.findByAdvisorAndUser(null, 1, 2));
    }
}
