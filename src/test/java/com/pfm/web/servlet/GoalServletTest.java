package com.pfm.web.servlet;

import com.pfm.dao.GoalDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.Goal;
import com.pfm.model.User;
import com.pfm.service.GoalService;
import com.pfm.web.filter.AuthenticationFilter;
import com.pfm.web.security.CsrfTokenManager;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GoalServletTest {

    private static final String CONTEXT_PATH = "/pfm";
    private static final String GOALS_JSP = "/WEB-INF/views/user/goals.jsp";

    private static final class RecordingGoalService extends GoalService {
        AppUser lastActor;
        int lastGoalId = -1;
        String lastGoalName;
        String lastDescription;
        BigDecimal lastAmount;
        LocalDate lastDeadline;
        final List<String> calls = new ArrayList<>();

        List<Goal> goalsToReturn = new ArrayList<>();
        Goal goalByIdToReturn;
        Goal createReturnGoal;
        Goal updateReturnGoal;
        Goal contributeReturnGoal;
        RuntimeException toThrow;
        RuntimeException mutationToThrow;

        RecordingGoalService() {
            super(new GoalDao());
        }

        @Override
        public Goal createGoal(AppUser actor, String goalName, String description,
                               BigDecimal targetAmount, LocalDate deadline) {
            calls.add("createGoal");
            lastActor = actor;
            lastGoalName = goalName;
            lastDescription = description;
            lastAmount = targetAmount;
            lastDeadline = deadline;
            if (mutationToThrow != null) {
                throw mutationToThrow;
            }
            if (toThrow != null) {
                throw toThrow;
            }
            return createReturnGoal != null
                    ? createReturnGoal
                    : new Goal(1, actor.getId(), goalName, description, targetAmount, deadline);
        }

        @Override
        public Goal getGoalById(AppUser actor, int goalId) {
            calls.add("getGoalById");
            lastActor = actor;
            lastGoalId = goalId;
            if (mutationToThrow != null) {
                throw mutationToThrow;
            }
            if (toThrow != null) {
                throw toThrow;
            }
            return goalByIdToReturn;
        }

        @Override
        public List<Goal> getGoalsByUser(AppUser actor) {
            calls.add("getGoalsByUser");
            lastActor = actor;
            if (toThrow != null) {
                throw toThrow;
            }
            return goalsToReturn;
        }

        @Override
        public Goal updateGoal(AppUser actor, int goalId, String goalName, String description,
                               BigDecimal targetAmount, LocalDate deadline) {
            calls.add("updateGoal");
            lastActor = actor;
            lastGoalId = goalId;
            lastGoalName = goalName;
            lastDescription = description;
            lastAmount = targetAmount;
            lastDeadline = deadline;
            if (mutationToThrow != null) {
                throw mutationToThrow;
            }
            if (toThrow != null) {
                throw toThrow;
            }
            return updateReturnGoal != null
                    ? updateReturnGoal
                    : new Goal(goalId, actor.getId(), goalName, description, targetAmount, deadline);
        }

        @Override
        public Goal addSavings(AppUser actor, int goalId, BigDecimal contribution) {
            calls.add("addSavings");
            lastActor = actor;
            lastGoalId = goalId;
            lastAmount = contribution;
            if (mutationToThrow != null) {
                throw mutationToThrow;
            }
            if (toThrow != null) {
                throw toThrow;
            }
            if (contributeReturnGoal != null) {
                return contributeReturnGoal;
            }
            Goal g = new Goal(goalId, actor.getId(), "Saved Goal", null, new BigDecimal("1000.00"), null);
            g.setSavedAmount(contribution);
            return g;
        }
    }

    private static final class MockHttpState {
        String method = "GET";
        String requestUri = CONTEXT_PATH + "/user/goals";
        final Map<String, String> params = new HashMap<>();
        final Map<String, Object> reqAttrs = new HashMap<>();
        final Map<String, Object> sessionAttrs = new HashMap<>();
        int status = HttpServletResponse.SC_OK;
        String redirectedTo;
        String forwardedTo;
        boolean sessionExists = true;

        HttpSession sessionProxy() {
            return (HttpSession) Proxy.newProxyInstance(
                    HttpSession.class.getClassLoader(),
                    new Class<?>[]{HttpSession.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "getId" -> "sess-1";
                        case "getAttribute" -> sessionAttrs.get((String) args[0]);
                        case "setAttribute" -> {
                            sessionAttrs.put((String) args[0], args[1]);
                            yield null;
                        }
                        case "removeAttribute" -> {
                            sessionAttrs.remove((String) args[0]);
                            yield null;
                        }
                        case "invalidate" -> {
                            sessionExists = false;
                            sessionAttrs.clear();
                            yield null;
                        }
                        default -> null;
                    });
        }

        HttpServletRequest requestProxy() {
            return (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "getMethod" -> method;
                        case "getContextPath" -> CONTEXT_PATH;
                        case "getRequestURI" -> requestUri;
                        case "getParameter" -> params.get((String) args[0]);
                        case "getAttribute" -> reqAttrs.get((String) args[0]);
                        case "setAttribute" -> {
                            reqAttrs.put((String) args[0], args[1]);
                            yield null;
                        }
                        case "getSession" -> {
                            if (args == null || args.length == 0 || Boolean.TRUE.equals(args[0])) {
                                sessionExists = true;
                                yield sessionProxy();
                            }
                            yield sessionExists ? sessionProxy() : null;
                        }
                        case "getRequestDispatcher" -> {
                            String path = (String) args[0];
                            yield (RequestDispatcher) Proxy.newProxyInstance(
                                    RequestDispatcher.class.getClassLoader(),
                                    new Class<?>[]{RequestDispatcher.class},
                                    (dp, dm, dargs) -> {
                                        if ("forward".equals(dm.getName())) {
                                            forwardedTo = path;
                                        }
                                        return null;
                                    });
                        }
                        default -> null;
                    });
        }

        HttpServletResponse responseProxy() {
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "setStatus" -> {
                            status = (Integer) args[0];
                            yield null;
                        }
                        case "getStatus" -> status;
                        case "sendRedirect" -> {
                            status = HttpServletResponse.SC_FOUND;
                            redirectedTo = (String) args[0];
                            yield null;
                        }
                        case "sendError" -> {
                            status = (Integer) args[0];
                            yield null;
                        }
                        default -> null;
                    });
        }
    }

    private static User userActor(int id) {
        return new User(id, "Alice", "alice@example.com", "hash");
    }

    private static MockHttpState authenticatedState(AppUser actor, String method) {
        MockHttpState state = new MockHttpState();
        state.method = method;
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, actor);
        state.sessionAttrs.put(CsrfTokenManager.SESSION_TOKEN_ATTR, "valid-csrf-token");
        return state;
    }

    @Test
    void doGetListsGoalsWithProgressAndRemainingAttributes() throws Exception {
        RecordingGoalService service = new RecordingGoalService();
        User alice = userActor(11);
        Goal g = new Goal(1, 11, "Laptop", "Work", new BigDecimal("1000.00"), LocalDate.of(2027, 1, 15));
        g.setSavedAmount(new BigDecimal("250.00"));
        service.goalsToReturn = List.of(g);

        MockHttpState state = authenticatedState(alice, "GET");
        new GoalServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(GOALS_JSP, state.forwardedTo);
        assertEquals(List.of("getGoalsByUser"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals(List.of(g), state.reqAttrs.get("goals"));

        @SuppressWarnings("unchecked")
        Map<Integer, BigDecimal> rem = (Map<Integer, BigDecimal>) state.reqAttrs.get("remainingAmounts");
        @SuppressWarnings("unchecked")
        Map<Integer, BigDecimal> prog = (Map<Integer, BigDecimal>) state.reqAttrs.get("progressPercents");
        assertEquals(new BigDecimal("750.00"), rem.get(1));
        assertEquals(new BigDecimal("25.00"), prog.get(1));
        assertNotNull(state.reqAttrs.get(CsrfTokenManager.REQUEST_TOKEN_ATTR));
    }

    @Test
    void doGetHandlesEmptyGoalList() throws Exception {
        RecordingGoalService service = new RecordingGoalService();
        MockHttpState state = authenticatedState(userActor(11), "GET");

        new GoalServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(GOALS_JSP, state.forwardedTo);
        assertEquals(List.of(), state.reqAttrs.get("goals"));
    }

    @Test
    void doGetLoadsEditGoalAndHandlesInvalidEditId() throws Exception {
        RecordingGoalService service = new RecordingGoalService();
        User alice = userActor(11);
        Goal existing = new Goal(5, 11, "Trip", null, new BigDecimal("500.00"), null);
        service.goalByIdToReturn = existing;

        MockHttpState state = authenticatedState(alice, "GET");
        state.params.put("editId", "5");
        new GoalServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(List.of("getGoalsByUser", "getGoalById"), service.calls);
        assertEquals(5, service.lastGoalId);
        assertEquals(existing, state.reqAttrs.get("editGoal"));

        RecordingGoalService badService = new RecordingGoalService();
        MockHttpState badState = authenticatedState(alice, "GET");
        badState.params.put("editId", "abc");
        new GoalServlet(badService).doGet(badState.requestProxy(), badState.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badState.status);
        assertNotNull(badState.reqAttrs.get("errorMessage"));
    }

    @Test
    void doGetSetsFlashMessagesForCreatedUpdatedContributedAndCompleted() throws Exception {
        for (String flag : List.of("created", "updated", "contributed")) {
            RecordingGoalService service = new RecordingGoalService();
            MockHttpState state = authenticatedState(userActor(11), "GET");
            state.params.put(flag, "1");
            if ("contributed".equals(flag)) {
                state.params.put("completed", "1");
            }
            new GoalServlet(service).doGet(state.requestProxy(), state.responseProxy());
            assertEquals(HttpServletResponse.SC_OK, state.status);
            assertNotNull(state.reqAttrs.get("successMessage"));
            if ("contributed".equals(flag)) {
                assertNotNull(state.reqAttrs.get("warningMessage"));
            }
        }
    }

    @Test
    void doPostCreateCallsServiceIgnoresForgedUserIdAndRedirects() throws Exception {
        RecordingGoalService service = new RecordingGoalService();
        User alice = userActor(11);
        MockHttpState state = authenticatedState(alice, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "create");
        state.params.put("userId", "999");
        state.params.put("goalName", "Emergency Fund");
        state.params.put("description", "6 months");
        state.params.put("targetAmount", "5000.00");
        state.params.put("deadline", "2027-06-30");

        new GoalServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/goals?created=1", state.redirectedTo);
        assertEquals(List.of("createGoal"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals("Emergency Fund", service.lastGoalName);
        assertEquals("6 months", service.lastDescription);
        assertEquals(new BigDecimal("5000.00"), service.lastAmount);
        assertEquals(LocalDate.of(2027, 6, 30), service.lastDeadline);
    }

    @Test
    void doPostUpdateCallsServiceAndRedirects() throws Exception {
        RecordingGoalService service = new RecordingGoalService();
        User alice = userActor(11);
        LocalDate historicalDeadline = LocalDate.of(2025, 1, 1);
        MockHttpState state = authenticatedState(alice, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "update");
        state.params.put("goalId", "7");
        state.params.put("userId", "999");
        state.params.put("status", "COMPLETED");
        state.params.put("goalName", "Updated Name");
        state.params.put("description", "Updated Desc");
        state.params.put("targetAmount", "1200.00");
        state.params.put("deadline", historicalDeadline.toString());

        new GoalServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/goals?updated=1", state.redirectedTo);
        assertEquals(List.of("updateGoal"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals(7, service.lastGoalId);
        assertEquals("Updated Name", service.lastGoalName);
        assertEquals(new BigDecimal("1200.00"), service.lastAmount);
        assertEquals(historicalDeadline, service.lastDeadline);
    }

    @Test
    void doPostContributeCallsAddSavingsAndRedirectsWithCompletedFlagWhenReached() throws Exception {
        RecordingGoalService service = new RecordingGoalService();
        User alice = userActor(11);
        Goal completedGoal = new Goal(8, 11, "Bike", null, new BigDecimal("500.00"), null);
        completedGoal.setSavedAmount(new BigDecimal("500.00"));
        service.contributeReturnGoal = completedGoal;

        MockHttpState state = authenticatedState(alice, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "contribute");
        state.params.put("goalId", "8");
        state.params.put("contribution", "200.00");

        new GoalServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/goals?contributed=1&completed=1", state.redirectedTo);
        assertEquals(List.of("addSavings"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals(8, service.lastGoalId);
        assertEquals(new BigDecimal("200.00"), service.lastAmount);
    }

    @Test
    void doPostRejectsExcessiveContributionAndCompletedGoalWith400() throws Exception {
        User alice = userActor(11);

        RecordingGoalService excessService = new RecordingGoalService();
        excessService.mutationToThrow = new IllegalArgumentException("Contribution exceeds remaining target amount");
        MockHttpState excessState = authenticatedState(alice, "POST");
        excessState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        excessState.params.put("action", "contribute");
        excessState.params.put("goalId", "8");
        excessState.params.put("contribution", "999.00");
        new GoalServlet(excessService).doPost(excessState.requestProxy(), excessState.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, excessState.status);
        assertEquals(GOALS_JSP, excessState.forwardedTo);
        assertEquals("Contribution exceeds remaining target amount", excessState.reqAttrs.get("errorMessage"));

        RecordingGoalService completedService = new RecordingGoalService();
        completedService.mutationToThrow = new IllegalStateException("Cannot contribute to a completed goal");
        MockHttpState completedState = authenticatedState(alice, "POST");
        completedState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        completedState.params.put("action", "contribute");
        completedState.params.put("goalId", "8");
        completedState.params.put("contribution", "10.00");
        new GoalServlet(completedService).doPost(completedState.requestProxy(), completedState.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, completedState.status);
        assertEquals("Cannot contribute to a completed goal", completedState.reqAttrs.get("errorMessage"));
    }

    @Test
    void doPostRejectsInvalidParametersDatesAmountsAndDeleteActionWith400() throws Exception {
        User alice = userActor(11);

        RecordingGoalService s1 = new RecordingGoalService();
        MockHttpState badTarget = authenticatedState(alice, "POST");
        badTarget.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badTarget.params.put("action", "create");
        badTarget.params.put("goalName", "Laptop");
        badTarget.params.put("targetAmount", "12.345");
        new GoalServlet(s1).doPost(badTarget.requestProxy(), badTarget.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badTarget.status);
        assertTrue(!s1.calls.contains("createGoal"));

        RecordingGoalService s2 = new RecordingGoalService();
        MockHttpState badDeadline = authenticatedState(alice, "POST");
        badDeadline.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badDeadline.params.put("action", "create");
        badDeadline.params.put("goalName", "Laptop");
        badDeadline.params.put("targetAmount", "100.00");
        badDeadline.params.put("deadline", "not-a-date");
        new GoalServlet(s2).doPost(badDeadline.requestProxy(), badDeadline.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badDeadline.status);
        assertTrue(!s2.calls.contains("createGoal"));

        RecordingGoalService s3 = new RecordingGoalService();
        MockHttpState badContrib = authenticatedState(alice, "POST");
        badContrib.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badContrib.params.put("action", "contribute");
        badContrib.params.put("goalId", "1");
        badContrib.params.put("contribution", "0.00");
        new GoalServlet(s3).doPost(badContrib.requestProxy(), badContrib.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badContrib.status);
        assertTrue(!s3.calls.contains("addSavings"));

        RecordingGoalService s4 = new RecordingGoalService();
        MockHttpState deleteAttempt = authenticatedState(alice, "POST");
        deleteAttempt.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        deleteAttempt.params.put("action", "delete");
        deleteAttempt.params.put("goalId", "1");
        new GoalServlet(s4).doPost(deleteAttempt.requestProxy(), deleteAttempt.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, deleteAttempt.status);
        assertEquals("Unsupported goal action.", deleteAttempt.reqAttrs.get("errorMessage"));
    }

    @Test
    void doPostRejectsMissingAndInvalidCsrfWith403AcrossAllMutations() throws Exception {
        for (String action : List.of("create", "update", "contribute")) {
            RecordingGoalService missing = new RecordingGoalService();
            MockHttpState missingState = authenticatedState(userActor(11), "POST");
            missingState.params.put("action", action);
            missingState.params.put("goalId", "1");
            new GoalServlet(missing).doPost(missingState.requestProxy(), missingState.responseProxy());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, missingState.status);
            assertTrue(missing.calls.isEmpty());
            assertNull(missingState.redirectedTo);

            RecordingGoalService invalid = new RecordingGoalService();
            MockHttpState invalidState = authenticatedState(userActor(11), "POST");
            invalidState.params.put("action", action);
            invalidState.params.put("goalId", "1");
            invalidState.params.put(CsrfTokenManager.FORM_PARAM, "wrong-token");
            new GoalServlet(invalid).doPost(invalidState.requestProxy(), invalidState.responseProxy());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, invalidState.status);
            assertTrue(invalid.calls.isEmpty());
            assertNull(invalidState.redirectedTo);
        }
    }

    @Test
    void returns403OnMissingActorWrongRoleAndUnauthorizedAccess() throws Exception {
        RecordingGoalService service = new RecordingGoalService();

        MockHttpState missingGet = new MockHttpState();
        missingGet.method = "GET";
        new GoalServlet(service).doGet(missingGet.requestProxy(), missingGet.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, missingGet.status);

        Admin admin = new Admin(1, "Admin", "admin@example.com", "hash");
        MockHttpState adminPost = authenticatedState(admin, "POST");
        adminPost.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        adminPost.params.put("action", "create");
        new GoalServlet(service).doPost(adminPost.requestProxy(), adminPost.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, adminPost.status);
        assertTrue(service.calls.isEmpty());

        RecordingGoalService unauthService = new RecordingGoalService();
        unauthService.toThrow = new UnauthorizedAccessException("Forbidden");
        MockHttpState unauthGet = authenticatedState(userActor(11), "GET");
        unauthGet.params.put("editId", "99");
        new GoalServlet(unauthService).doGet(unauthGet.requestProxy(), unauthGet.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, unauthGet.status);
    }

    @Test
    void returns500WhenDataAccessExceptionThrown() throws Exception {
        RecordingGoalService getService = new RecordingGoalService();
        getService.toThrow = new DataAccessException("DB error", new RuntimeException("boom"));
        MockHttpState getState = authenticatedState(userActor(11), "GET");
        new GoalServlet(getService).doGet(getState.requestProxy(), getState.responseProxy());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, getState.status);

        RecordingGoalService postService = new RecordingGoalService();
        postService.toThrow = new DataAccessException("DB error", new RuntimeException("boom"));
        MockHttpState postState = authenticatedState(userActor(11), "POST");
        postState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        postState.params.put("action", "contribute");
        postState.params.put("goalId", "1");
        postState.params.put("contribution", "10.00");
        new GoalServlet(postService).doPost(postState.requestProxy(), postState.responseProxy());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, postState.status);
    }
}
