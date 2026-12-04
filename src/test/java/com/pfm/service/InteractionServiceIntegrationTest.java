package com.pfm.service;

import com.pfm.dao.InteractionDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Interaction;
import com.pfm.model.User;
import com.pfm.util.DBConnectionUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InteractionServiceIntegrationTest {

    private final UserDao userDao = new UserDao();
    private final InteractionDao interactionDao = new InteractionDao();
    private final InteractionService interactionService = new InteractionService(interactionDao, userDao);
    private final List<Integer> createdUserIds = new ArrayList<>();

    private FinancialAdvisor advisor1;
    private FinancialAdvisor advisor2;
    private User user1;
    private User user2;
    private Admin admin;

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
        advisor1 = new FinancialAdvisor(0, "Int Advisor 1", "ia1_" + suffix + "@pfm-test.local", "hash");
        advisor2 = new FinancialAdvisor(0, "Int Advisor 2", "ia2_" + suffix + "@pfm-test.local", "hash");
        user1 = new User(0, "Int User 1", "iu1_" + suffix + "@pfm-test.local", "hash");
        user2 = new User(0, "Int User 2", "iu2_" + suffix + "@pfm-test.local", "hash");
        admin = new Admin(0, "Int Admin", "iadm_" + suffix + "@pfm-test.local", "hash");

        userDao.save(advisor1);
        userDao.save(advisor2);
        userDao.save(user1);
        userDao.save(user2);
        userDao.save(admin);

        createdUserIds.add(advisor1.getId());
        createdUserIds.add(advisor2.getId());
        createdUserIds.add(user1.getId());
        createdUserIds.add(user2.getId());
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
    void sendAndRetrieveInteractions_deterministicChronologicalOrderingAndIsolation() {
        Interaction m1 = interactionService.sendMessage(advisor1, user1.getId(), "  First check-in  ");
        Interaction m2 = interactionService.sendMessage(advisor1, user1.getId(), "Second check-in");
        Interaction mOtherUser = interactionService.sendMessage(advisor1, user2.getId(), "Check-in for user2");
        Interaction mOtherAdvisor = interactionService.sendMessage(advisor2, user1.getId(), "Message from advisor2");

        assertTrue(m1.getId() > 0);
        assertEquals("First check-in", m1.getMessage());
        assertNotNull(m1.getTimestamp());

        // Advisor1 sees only interactions involving advisor1, ordered chronologically (timestamp ASC, id ASC)
        List<Interaction> advisor1List = interactionService.getAdvisorInteractions(advisor1);
        assertEquals(3, advisor1List.size());
        assertEquals(m1.getId(), advisor1List.get(0).getId());
        assertEquals(m2.getId(), advisor1List.get(1).getId());
        assertEquals(mOtherUser.getId(), advisor1List.get(2).getId());
        assertTrue(advisor1List.stream().noneMatch(i -> i.getId() == mOtherAdvisor.getId()));

        // User1 sees only interactions involving user1, ordered chronologically
        List<Interaction> user1List = interactionService.getUserInteractions(user1);
        assertEquals(3, user1List.size());
        assertEquals(m1.getId(), user1List.get(0).getId());
        assertEquals(m2.getId(), user1List.get(1).getId());
        assertEquals(mOtherAdvisor.getId(), user1List.get(2).getId());
        assertTrue(user1List.stream().noneMatch(i -> i.getId() == mOtherUser.getId()));

        // Conversation scoped to exact (advisor1, user1) pair from both perspectives
        List<Interaction> advConv = interactionService.getConversation(advisor1, user1.getId());
        List<Interaction> userConv = interactionService.getConversation(user1, advisor1.getId());
        assertEquals(2, advConv.size());
        assertEquals(2, userConv.size());
        assertEquals(m1.getId(), advConv.get(0).getId());
        assertEquals(m2.getId(), advConv.get(1).getId());
        assertEquals(m1.getId(), userConv.get(0).getId());
        assertEquals(m2.getId(), userConv.get(1).getId());

        // User2 sees only their single message
        List<Interaction> user2List = interactionService.getUserInteractions(user2);
        assertEquals(1, user2List.size());
        assertEquals(mOtherUser.getId(), user2List.get(0).getId());
    }

    @Test
    void sendAndQueryInteractions_invalidParticipantsAndImpersonation_rejected() {
        // Invalid target participants
        assertThrows(IllegalArgumentException.class,
                () -> interactionService.sendMessage(advisor1, 999_999_999, "Hello"));
        assertThrows(IllegalArgumentException.class,
                () -> interactionService.sendMessage(advisor1, admin.getId(), "Hello Admin"));
        assertThrows(IllegalArgumentException.class,
                () -> interactionService.sendMessage(advisor1, advisor2.getId(), "Hello Advisor"));

        // Conversation with wrong role as counterpart
        assertThrows(IllegalArgumentException.class,
                () -> interactionService.getConversation(user1, user2.getId()));
        assertThrows(IllegalArgumentException.class,
                () -> interactionService.getConversation(advisor1, admin.getId()));

        // Impersonation: standard User ID wrapped in FinancialAdvisor object
        FinancialAdvisor impersonator = new FinancialAdvisor(
                user1.getId(), user1.getName(), user1.getEmail(), "hash");
        assertThrows(UnauthorizedAccessException.class,
                () -> interactionService.sendMessage(impersonator, user2.getId(), "Spoofed message"));
        assertThrows(UnauthorizedAccessException.class,
                () -> interactionService.getAdvisorInteractions(impersonator));
        assertThrows(UnauthorizedAccessException.class,
                () -> interactionService.getConversation(impersonator, user2.getId()));
    }
}
