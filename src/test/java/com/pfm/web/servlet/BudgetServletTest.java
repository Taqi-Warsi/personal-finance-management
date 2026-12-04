package com.pfm.web.servlet;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.Budget;
import com.pfm.model.User;
import com.pfm.service.BudgetService;
import com.pfm.web.filter.AuthenticationFilter;
import com.pfm.web.security.CsrfTokenManager;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BudgetServletTest {

    private static final String CONTEXT_PATH = "/pfm";
    private static final String BUDGETS_JSP = "/WEB-INF/views/user/budgets.jsp";

    private static final class RecordingBudgetService extends BudgetService {
        AppUser lastActor;
        String lastCategory;
        String lastMonthStr;
        YearMonth lastYearMonth;
        BigDecimal lastLimit;
        int lastBudgetId = -1;
        final List<String> calls = new ArrayList<>();

        List<Budget> budgetsToReturn = new ArrayList<>();
        Budget budgetByIdToReturn;
        Budget createdBudgetToReturn;
        Budget updatedBudgetToReturn;
        RuntimeException toThrow;
        InvalidBudgetException budgetExceptionToThrow;

        RecordingBudgetService() {
            super(new BudgetDao(), new ExpenseDao(), new UserDao());
        }

        @Override
        public Budget createBudget(AppUser actor, String category, String month, BigDecimal limit)
                throws InvalidBudgetException {
            calls.add("createBudget");
            lastActor = actor;
            lastCategory = category;
            lastMonthStr = month;
            lastLimit = limit;
            if (budgetExceptionToThrow != null) {
                throw budgetExceptionToThrow;
            }
            if (toThrow != null) {
                throw toThrow;
            }
            return createdBudgetToReturn != null
                    ? createdBudgetToReturn
                    : new Budget(1, actor.getId(), category, month, limit);
        }

        @Override
        public Budget getBudgetById(AppUser actor, int budgetId) {
            calls.add("getBudgetById");
            lastActor = actor;
            lastBudgetId = budgetId;
            if (toThrow != null) {
                throw toThrow;
            }
            return budgetByIdToReturn;
        }

        @Override
        public List<Budget> getBudgetsByUser(AppUser actor) {
            calls.add("getBudgetsByUser");
            lastActor = actor;
            if (toThrow != null) {
                throw toThrow;
            }
            return budgetsToReturn;
        }

        @Override
        public List<Budget> getBudgetsByMonth(AppUser actor, YearMonth month) {
            calls.add("getBudgetsByMonth");
            lastActor = actor;
            lastYearMonth = month;
            if (toThrow != null) {
                throw toThrow;
            }
            return budgetsToReturn;
        }

        @Override
        public Budget updateBudgetLimit(AppUser actor, int budgetId, BigDecimal newLimit)
                throws InvalidBudgetException {
            calls.add("updateBudgetLimit");
            lastActor = actor;
            lastBudgetId = budgetId;
            lastLimit = newLimit;
            if (budgetExceptionToThrow != null) {
                throw budgetExceptionToThrow;
            }
            if (toThrow != null) {
                throw toThrow;
            }
            return updatedBudgetToReturn != null
                    ? updatedBudgetToReturn
                    : new Budget(budgetId, actor.getId(), "Food", "2026-10", newLimit);
        }

        @Override
        public void deleteBudget(AppUser actor, int budgetId) {
            calls.add("deleteBudget");
            lastActor = actor;
            lastBudgetId = budgetId;
            if (toThrow != null) {
                throw toThrow;
            }
        }
    }

    private static final class MockHttpState {
        String method = "GET";
        String requestUri = CONTEXT_PATH + "/user/budgets";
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
    void doGetListsBudgetsIncludingExceededAndNegativeRemaining() throws Exception {
        RecordingBudgetService service = new RecordingBudgetService();
        User alice = userActor(11);
        Budget exceeded = new Budget(1, 11, "Food", "2026-10", new BigDecimal("100.00"));
        exceeded.setSpentAmount(new BigDecimal("140.00"));
        service.budgetsToReturn = List.of(exceeded);

        MockHttpState state = authenticatedState(alice, "GET");
        new BudgetServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(BUDGETS_JSP, state.forwardedTo);
        assertEquals(List.of("getBudgetsByUser"), service.calls);
        assertEquals(alice, service.lastActor);
        @SuppressWarnings("unchecked")
        List<Budget> rendered = (List<Budget>) state.reqAttrs.get("budgets");
        assertEquals(1, rendered.size());
        assertTrue(rendered.get(0).isExceeded());
        assertEquals(new BigDecimal("-40.00"), rendered.get(0).getRemainingAmount());
        assertNotNull(state.reqAttrs.get(CsrfTokenManager.REQUEST_TOKEN_ATTR));
    }

    @Test
    void doGetFiltersByMonthAndRejectsInvalidMonthWith400() throws Exception {
        RecordingBudgetService service = new RecordingBudgetService();
        User alice = userActor(11);

        MockHttpState validFilter = authenticatedState(alice, "GET");
        validFilter.params.put("month", "2026-10");
        new BudgetServlet(service).doGet(validFilter.requestProxy(), validFilter.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, validFilter.status);
        assertEquals(List.of("getBudgetsByMonth"), service.calls);
        assertEquals(YearMonth.of(2026, 10), service.lastYearMonth);
        assertEquals("2026-10", validFilter.reqAttrs.get("filterMonth"));

        RecordingBudgetService badService = new RecordingBudgetService();
        MockHttpState badFilter = authenticatedState(alice, "GET");
        badFilter.params.put("month", "2026-13");
        new BudgetServlet(badService).doGet(badFilter.requestProxy(), badFilter.responseProxy());

        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badFilter.status);
        assertEquals(BUDGETS_JSP, badFilter.forwardedTo);
        assertNotNull(badFilter.reqAttrs.get("errorMessage"));
        assertTrue(!badService.calls.contains("getBudgetsByMonth"));
    }

    @Test
    void doGetLoadsEditBudgetAndHandlesInvalidEditId() throws Exception {
        RecordingBudgetService service = new RecordingBudgetService();
        User alice = userActor(11);
        Budget existing = new Budget(5, 11, "Travel", "2026-10", new BigDecimal("300.00"));
        existing.setSpentAmount(new BigDecimal("120.00"));
        service.budgetByIdToReturn = existing;

        MockHttpState state = authenticatedState(alice, "GET");
        state.params.put("editId", "5");
        new BudgetServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(List.of("getBudgetsByUser", "getBudgetById"), service.calls);
        assertEquals(5, service.lastBudgetId);
        assertEquals(existing, state.reqAttrs.get("editBudget"));

        RecordingBudgetService badIdService = new RecordingBudgetService();
        MockHttpState badId = authenticatedState(alice, "GET");
        badId.params.put("editId", "0");
        new BudgetServlet(badIdService).doGet(badId.requestProxy(), badId.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badId.status);
        assertNotNull(badId.reqAttrs.get("errorMessage"));
    }

    @Test
    void doGetSetsFlashMessagesForCreatedUpdatedDeleted() throws Exception {
        for (String flag : List.of("created", "updated", "deleted")) {
            RecordingBudgetService service = new RecordingBudgetService();
            MockHttpState state = authenticatedState(userActor(11), "GET");
            state.params.put(flag, "1");

            new BudgetServlet(service).doGet(state.requestProxy(), state.responseProxy());

            assertEquals(HttpServletResponse.SC_OK, state.status);
            assertNotNull(state.reqAttrs.get("successMessage"));
        }
    }

    @Test
    void doPostCreateCallsServiceIgnoresForgedUserIdAndRedirects() throws Exception {
        RecordingBudgetService service = new RecordingBudgetService();
        User alice = userActor(11);
        MockHttpState state = authenticatedState(alice, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "create");
        state.params.put("userId", "999");
        state.params.put("category", "Food");
        state.params.put("month", "2026-10");
        state.params.put("limitAmount", "500.00");

        new BudgetServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/budgets?created=1", state.redirectedTo);
        assertEquals(List.of("createBudget"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals("Food", service.lastCategory);
        assertEquals("2026-10", service.lastMonthStr);
        assertEquals(new BigDecimal("500.00"), service.lastLimit);
    }

    @Test
    void doPostUpdateCallsUpdateLimitOnlyAndRedirects() throws Exception {
        RecordingBudgetService service = new RecordingBudgetService();
        User alice = userActor(11);
        MockHttpState state = authenticatedState(alice, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "update");
        state.params.put("budgetId", "7");
        state.params.put("userId", "999");
        state.params.put("category", "ForgedCategory");
        state.params.put("month", "2099-01");
        state.params.put("limitAmount", "750.50");

        new BudgetServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/budgets?updated=1", state.redirectedTo);
        assertEquals(List.of("updateBudgetLimit"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals(7, service.lastBudgetId);
        assertEquals(new BigDecimal("750.50"), service.lastLimit);
    }

    @Test
    void doPostDeleteCallsServiceAndRedirects() throws Exception {
        RecordingBudgetService service = new RecordingBudgetService();
        User alice = userActor(11);
        MockHttpState state = authenticatedState(alice, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "delete");
        state.params.put("budgetId", "14");

        new BudgetServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/budgets?deleted=1", state.redirectedTo);
        assertEquals(List.of("deleteBudget"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals(14, service.lastBudgetId);
    }

    @Test
    void doPostHandlesDuplicateBudgetWith400AndSafeMessage() throws Exception {
        RecordingBudgetService service = new RecordingBudgetService();
        service.budgetExceptionToThrow = new InvalidBudgetException("A budget for Food in 2026-10 already exists");
        MockHttpState state = authenticatedState(userActor(11), "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "create");
        state.params.put("category", "Food");
        state.params.put("month", "2026-10");
        state.params.put("limitAmount", "500.00");

        new BudgetServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_BAD_REQUEST, state.status);
        assertEquals(BUDGETS_JSP, state.forwardedTo);
        assertEquals("A budget for Food in 2026-10 already exists", state.reqAttrs.get("errorMessage"));
        assertEquals("Food", state.reqAttrs.get("formCategory"));
        assertEquals("2026-10", state.reqAttrs.get("formMonth"));
        assertEquals("500.00", state.reqAttrs.get("formLimitAmount"));
    }

    @Test
    void doPostRejectsMissingAndInvalidCsrfWith403AcrossAllMutations() throws Exception {
        for (String action : List.of("create", "update", "delete")) {
            RecordingBudgetService missing = new RecordingBudgetService();
            MockHttpState missingState = authenticatedState(userActor(11), "POST");
            missingState.params.put("action", action);
            missingState.params.put("budgetId", "1");
            new BudgetServlet(missing).doPost(missingState.requestProxy(), missingState.responseProxy());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, missingState.status);
            assertTrue(missing.calls.isEmpty());
            assertNull(missingState.redirectedTo);

            RecordingBudgetService invalid = new RecordingBudgetService();
            MockHttpState invalidState = authenticatedState(userActor(11), "POST");
            invalidState.params.put("action", action);
            invalidState.params.put("budgetId", "1");
            invalidState.params.put(CsrfTokenManager.FORM_PARAM, "wrong-token");
            new BudgetServlet(invalid).doPost(invalidState.requestProxy(), invalidState.responseProxy());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, invalidState.status);
            assertTrue(invalid.calls.isEmpty());
            assertNull(invalidState.redirectedTo);
        }
    }

    @Test
    void doPostRejectsInvalidAndMissingParametersWith400() throws Exception {
        User alice = userActor(11);

        RecordingBudgetService s1 = new RecordingBudgetService();
        MockHttpState badLimit = authenticatedState(alice, "POST");
        badLimit.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badLimit.params.put("action", "create");
        badLimit.params.put("category", "Food");
        badLimit.params.put("month", "2026-10");
        badLimit.params.put("limitAmount", "12.345");
        new BudgetServlet(s1).doPost(badLimit.requestProxy(), badLimit.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badLimit.status);
        assertTrue(!s1.calls.contains("createBudget"));

        RecordingBudgetService s2 = new RecordingBudgetService();
        MockHttpState badMonth = authenticatedState(alice, "POST");
        badMonth.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badMonth.params.put("action", "create");
        badMonth.params.put("category", "Food");
        badMonth.params.put("month", "2026-13");
        badMonth.params.put("limitAmount", "100.00");
        new BudgetServlet(s2).doPost(badMonth.requestProxy(), badMonth.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badMonth.status);
        assertTrue(!s2.calls.contains("createBudget"));

        RecordingBudgetService s3 = new RecordingBudgetService();
        MockHttpState blankCat = authenticatedState(alice, "POST");
        blankCat.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        blankCat.params.put("action", "create");
        blankCat.params.put("category", "   ");
        blankCat.params.put("month", "2026-10");
        blankCat.params.put("limitAmount", "100.00");
        new BudgetServlet(s3).doPost(blankCat.requestProxy(), blankCat.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, blankCat.status);
        assertTrue(!s3.calls.contains("createBudget"));

        RecordingBudgetService s4 = new RecordingBudgetService();
        MockHttpState badId = authenticatedState(alice, "POST");
        badId.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badId.params.put("action", "update");
        badId.params.put("budgetId", "abc");
        badId.params.put("limitAmount", "100.00");
        new BudgetServlet(s4).doPost(badId.requestProxy(), badId.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badId.status);
        assertTrue(!s4.calls.contains("updateBudgetLimit"));

        RecordingBudgetService s5 = new RecordingBudgetService();
        MockHttpState badAction = authenticatedState(alice, "POST");
        badAction.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badAction.params.put("action", "unknown");
        new BudgetServlet(s5).doPost(badAction.requestProxy(), badAction.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badAction.status);
    }

    @Test
    void returns403OnCrossUserUnauthorizedAccessException() throws Exception {
        User alice = userActor(11);

        RecordingBudgetService getService = new RecordingBudgetService();
        getService.toThrow = new UnauthorizedAccessException("Forbidden");
        MockHttpState getState = authenticatedState(alice, "GET");
        getState.params.put("editId", "99");
        new BudgetServlet(getService).doGet(getState.requestProxy(), getState.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, getState.status);

        RecordingBudgetService updateService = new RecordingBudgetService();
        updateService.toThrow = new UnauthorizedAccessException("Forbidden");
        MockHttpState updateState = authenticatedState(alice, "POST");
        updateState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        updateState.params.put("action", "update");
        updateState.params.put("budgetId", "99");
        updateState.params.put("limitAmount", "200.00");
        new BudgetServlet(updateService).doPost(updateState.requestProxy(), updateState.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, updateState.status);

        RecordingBudgetService deleteService = new RecordingBudgetService();
        deleteService.toThrow = new UnauthorizedAccessException("Forbidden");
        MockHttpState deleteState = authenticatedState(alice, "POST");
        deleteState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        deleteState.params.put("action", "delete");
        deleteState.params.put("budgetId", "99");
        new BudgetServlet(deleteService).doPost(deleteState.requestProxy(), deleteState.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, deleteState.status);
    }

    @Test
    void returns403WhenActorMissingOrNotUserRole() throws Exception {
        RecordingBudgetService service = new RecordingBudgetService();

        MockHttpState missingGet = new MockHttpState();
        missingGet.method = "GET";
        new BudgetServlet(service).doGet(missingGet.requestProxy(), missingGet.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, missingGet.status);

        Admin admin = new Admin(1, "Admin", "admin@example.com", "hash");
        MockHttpState adminPost = authenticatedState(admin, "POST");
        adminPost.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        adminPost.params.put("action", "create");
        new BudgetServlet(service).doPost(adminPost.requestProxy(), adminPost.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, adminPost.status);
        assertTrue(service.calls.isEmpty());
    }

    @Test
    void returns500WhenDataAccessExceptionThrown() throws Exception {
        RecordingBudgetService getService = new RecordingBudgetService();
        getService.toThrow = new DataAccessException("DB error", new RuntimeException("boom"));
        MockHttpState getState = authenticatedState(userActor(11), "GET");
        new BudgetServlet(getService).doGet(getState.requestProxy(), getState.responseProxy());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, getState.status);

        RecordingBudgetService postService = new RecordingBudgetService();
        postService.toThrow = new DataAccessException("DB error", new RuntimeException("boom"));
        MockHttpState postState = authenticatedState(userActor(11), "POST");
        postState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        postState.params.put("action", "delete");
        postState.params.put("budgetId", "1");
        new BudgetServlet(postService).doPost(postState.requestProxy(), postState.responseProxy());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, postState.status);
    }
}
