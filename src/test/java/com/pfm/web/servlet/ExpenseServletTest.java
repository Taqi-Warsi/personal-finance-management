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
import com.pfm.model.Expense;
import com.pfm.model.User;
import com.pfm.service.ExpenseService;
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

class ExpenseServletTest {

    private static final String CONTEXT_PATH = "/pfm";
    private static final String EXPENSES_JSP = "/WEB-INF/views/user/expenses.jsp";

    private static final class RecordingExpenseService extends ExpenseService {
        AppUser lastActor;
        Expense lastExpense;
        int lastExpenseId = -1;
        LocalDate lastStartDate;
        LocalDate lastEndDate;
        final List<String> calls = new ArrayList<>();

        List<Expense> expensesToReturn = new ArrayList<>();
        Expense expenseByIdToReturn;
        Budget addReturnBudget;
        RuntimeException toThrow;
        InvalidBudgetException budgetExceptionToThrow;

        RecordingExpenseService() {
            super(new ExpenseDao(), new BudgetDao(), new UserDao());
        }

        @Override
        public Budget addExpense(AppUser actor, Expense expense) throws InvalidBudgetException {
            calls.add("addExpense");
            lastActor = actor;
            lastExpense = expense;
            if (budgetExceptionToThrow != null) {
                throw budgetExceptionToThrow;
            }
            if (toThrow != null) {
                throw toThrow;
            }
            return addReturnBudget;
        }

        @Override
        public Expense getExpenseById(AppUser actor, int expenseId) {
            calls.add("getExpenseById");
            lastActor = actor;
            lastExpenseId = expenseId;
            if (toThrow != null) {
                throw toThrow;
            }
            return expenseByIdToReturn;
        }

        @Override
        public List<Expense> getExpensesByUser(AppUser actor) {
            calls.add("getExpensesByUser");
            lastActor = actor;
            if (toThrow != null) {
                throw toThrow;
            }
            return expensesToReturn;
        }

        @Override
        public List<Expense> getExpensesByDateRange(AppUser actor, LocalDate startDate, LocalDate endDate) {
            calls.add("getExpensesByDateRange");
            lastActor = actor;
            lastStartDate = startDate;
            lastEndDate = endDate;
            if (toThrow != null) {
                throw toThrow;
            }
            return expensesToReturn;
        }

        @Override
        public Expense updateExpense(AppUser actor, int expenseId, Expense updatedExpense)
                throws InvalidBudgetException {
            calls.add("updateExpense");
            lastActor = actor;
            lastExpenseId = expenseId;
            lastExpense = updatedExpense;
            if (budgetExceptionToThrow != null) {
                throw budgetExceptionToThrow;
            }
            if (toThrow != null) {
                throw toThrow;
            }
            return updatedExpense;
        }

        @Override
        public void deleteExpense(AppUser actor, int expenseId) {
            calls.add("deleteExpense");
            lastActor = actor;
            lastExpenseId = expenseId;
            if (toThrow != null) {
                throw toThrow;
            }
        }
    }

    private static final class MockHttpState {
        String method = "GET";
        String requestUri = CONTEXT_PATH + "/user/expenses";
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
    void doGetListsExpensesAndForwardsToJsp() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        User alice = userActor(11);
        Expense row = new Expense(1, 11, "Food", new BigDecimal("25.50"), LocalDate.of(2026, 10, 5), "Lunch");
        service.expensesToReturn = List.of(row);

        MockHttpState state = authenticatedState(alice, "GET");
        ExpenseServlet servlet = new ExpenseServlet(service);

        servlet.doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(EXPENSES_JSP, state.forwardedTo);
        assertEquals(List.of("getExpensesByUser"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals(List.of(row), state.reqAttrs.get("expenses"));
        assertNotNull(state.reqAttrs.get(CsrfTokenManager.REQUEST_TOKEN_ATTR));
    }

    @Test
    void doGetFiltersByDateRangeWhenBothDatesProvided() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        User alice = userActor(11);

        MockHttpState state = authenticatedState(alice, "GET");
        state.params.put("startDate", "2026-10-01");
        state.params.put("endDate", "2026-10-31");

        new ExpenseServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(EXPENSES_JSP, state.forwardedTo);
        assertEquals(List.of("getExpensesByDateRange"), service.calls);
        assertEquals(LocalDate.of(2026, 10, 1), service.lastStartDate);
        assertEquals(LocalDate.of(2026, 10, 31), service.lastEndDate);
        assertEquals("2026-10-01", state.reqAttrs.get("filterStartDate"));
        assertEquals("2026-10-31", state.reqAttrs.get("filterEndDate"));
    }

    @Test
    void doGetRejectsPartialOrReversedDateRangeWith400() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        User alice = userActor(11);

        MockHttpState partial = authenticatedState(alice, "GET");
        partial.params.put("startDate", "2026-10-01");
        new ExpenseServlet(service).doGet(partial.requestProxy(), partial.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, partial.status);
        assertEquals(EXPENSES_JSP, partial.forwardedTo);
        assertNotNull(partial.reqAttrs.get("errorMessage"));
        assertTrue(!service.calls.contains("getExpensesByDateRange"));

        service.calls.clear();
        MockHttpState reversed = authenticatedState(alice, "GET");
        reversed.params.put("startDate", "2026-10-31");
        reversed.params.put("endDate", "2026-10-01");
        new ExpenseServlet(service).doGet(reversed.requestProxy(), reversed.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, reversed.status);
        assertTrue(!service.calls.contains("getExpensesByDateRange"));
    }

    @Test
    void doGetLoadsEditExpenseAndHandlesInvalidEditId() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        User alice = userActor(11);
        Expense existing = new Expense(5, 11, "Travel", new BigDecimal("80.00"), LocalDate.of(2026, 10, 8), "Train");
        service.expenseByIdToReturn = existing;

        MockHttpState state = authenticatedState(alice, "GET");
        state.params.put("editId", "5");
        new ExpenseServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(List.of("getExpensesByUser", "getExpenseById"), service.calls);
        assertEquals(5, service.lastExpenseId);
        assertEquals(existing, state.reqAttrs.get("editExpense"));

        RecordingExpenseService badIdService = new RecordingExpenseService();
        MockHttpState badId = authenticatedState(alice, "GET");
        badId.params.put("editId", "abc");
        new ExpenseServlet(badIdService).doGet(badId.requestProxy(), badId.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badId.status);
        assertNotNull(badId.reqAttrs.get("errorMessage"));
    }

    @Test
    void doGetSetsFlashAndOverspentWarningAttributes() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        MockHttpState state = authenticatedState(userActor(11), "GET");
        state.params.put("added", "1");
        state.params.put("overspent", "1");

        new ExpenseServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertNotNull(state.reqAttrs.get("successMessage"));
        assertNotNull(state.reqAttrs.get("warningMessage"));
    }

    @Test
    void doPostAddCallsServiceIgnoresForgedUserIdAndRedirects() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        User alice = userActor(11);
        MockHttpState state = authenticatedState(alice, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "add");
        state.params.put("userId", "999");
        state.params.put("category", "Groceries");
        state.params.put("amount", "45.75");
        state.params.put("expenseDate", "2026-10-12");
        state.params.put("note", "Weekly market");

        new ExpenseServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/expenses?added=1", state.redirectedTo);
        assertEquals(List.of("addExpense"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals(11, service.lastExpense.getUserId());
        assertEquals("Groceries", service.lastExpense.getCategory());
        assertEquals(new BigDecimal("45.75"), service.lastExpense.getAmount());
        assertEquals(LocalDate.of(2026, 10, 12), service.lastExpense.getExpenseDate());
        assertEquals("Weekly market", service.lastExpense.getNote());
    }

    @Test
    void doPostAddRedirectsWithOverspentFlagWhenBudgetExceeded() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        Budget budget = new Budget(3, 11, "Food", "2026-10", new BigDecimal("100.00"));
        budget.setSpentAmount(new BigDecimal("125.00"));
        service.addReturnBudget = budget;

        MockHttpState state = authenticatedState(userActor(11), "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "add");
        state.params.put("category", "Food");
        state.params.put("amount", "30.00");
        state.params.put("expenseDate", "2026-10-15");

        new ExpenseServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/expenses?added=1&overspent=1", state.redirectedTo);
    }

    @Test
    void doPostUpdateCallsServiceAndRedirects() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        User alice = userActor(11);
        MockHttpState state = authenticatedState(alice, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "update");
        state.params.put("expenseId", "7");
        state.params.put("userId", "999");
        state.params.put("category", "Utilities");
        state.params.put("amount", "99.90");
        state.params.put("expenseDate", "2026-10-20");
        state.params.put("note", "Internet");

        new ExpenseServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/expenses?updated=1", state.redirectedTo);
        assertEquals(List.of("updateExpense"), service.calls);
        assertEquals(7, service.lastExpenseId);
        assertEquals(11, service.lastExpense.getUserId());
        assertEquals("Utilities", service.lastExpense.getCategory());
        assertEquals(new BigDecimal("99.90"), service.lastExpense.getAmount());
    }

    @Test
    void doPostDeleteCallsServiceAndRedirects() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        User alice = userActor(11);
        MockHttpState state = authenticatedState(alice, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "delete");
        state.params.put("expenseId", "14");

        new ExpenseServlet(service).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/user/expenses?deleted=1", state.redirectedTo);
        assertEquals(List.of("deleteExpense"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals(14, service.lastExpenseId);
    }

    @Test
    void doPostRejectsMissingOrInvalidCsrfWith403AcrossAllMutations() throws Exception {
        for (String action : List.of("add", "update", "delete")) {
            RecordingExpenseService service = new RecordingExpenseService();
            MockHttpState state = authenticatedState(userActor(11), "POST");
            state.params.put("action", action);
            state.params.put("expenseId", "1");
            state.params.put(CsrfTokenManager.FORM_PARAM, "wrong-token");

            new ExpenseServlet(service).doPost(state.requestProxy(), state.responseProxy());

            assertEquals(HttpServletResponse.SC_FORBIDDEN, state.status);
            assertTrue(service.calls.isEmpty());
            assertNull(state.redirectedTo);
        }
    }

    @Test
    void doPostRejectsInvalidAmountDateIdAndActionWith400() throws Exception {
        User alice = userActor(11);

        RecordingExpenseService s1 = new RecordingExpenseService();
        MockHttpState badAmount = authenticatedState(alice, "POST");
        badAmount.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badAmount.params.put("action", "add");
        badAmount.params.put("category", "Food");
        badAmount.params.put("amount", "12.345");
        badAmount.params.put("expenseDate", "2026-10-12");
        new ExpenseServlet(s1).doPost(badAmount.requestProxy(), badAmount.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badAmount.status);
        assertEquals(EXPENSES_JSP, badAmount.forwardedTo);
        assertTrue(!s1.calls.contains("addExpense"));

        RecordingExpenseService s2 = new RecordingExpenseService();
        MockHttpState badDate = authenticatedState(alice, "POST");
        badDate.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badDate.params.put("action", "add");
        badDate.params.put("category", "Food");
        badDate.params.put("amount", "10.00");
        badDate.params.put("expenseDate", "not-a-date");
        new ExpenseServlet(s2).doPost(badDate.requestProxy(), badDate.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badDate.status);
        assertTrue(!s2.calls.contains("addExpense"));

        RecordingExpenseService s3 = new RecordingExpenseService();
        MockHttpState badId = authenticatedState(alice, "POST");
        badId.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badId.params.put("action", "delete");
        badId.params.put("expenseId", "0");
        new ExpenseServlet(s3).doPost(badId.requestProxy(), badId.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badId.status);
        assertTrue(!s3.calls.contains("deleteExpense"));

        RecordingExpenseService s4 = new RecordingExpenseService();
        MockHttpState badAction = authenticatedState(alice, "POST");
        badAction.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badAction.params.put("action", "unknown");
        new ExpenseServlet(s4).doPost(badAction.requestProxy(), badAction.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badAction.status);
    }

    @Test
    void returns403OnCrossUserUnauthorizedAccessException() throws Exception {
        User alice = userActor(11);

        RecordingExpenseService getService = new RecordingExpenseService();
        getService.toThrow = new UnauthorizedAccessException("Forbidden");
        MockHttpState getState = authenticatedState(alice, "GET");
        getState.params.put("editId", "99");
        new ExpenseServlet(getService).doGet(getState.requestProxy(), getState.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, getState.status);

        RecordingExpenseService postService = new RecordingExpenseService();
        postService.toThrow = new UnauthorizedAccessException("Forbidden");
        MockHttpState postState = authenticatedState(alice, "POST");
        postState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        postState.params.put("action", "delete");
        postState.params.put("expenseId", "99");
        new ExpenseServlet(postService).doPost(postState.requestProxy(), postState.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, postState.status);
    }

    @Test
    void returns403WhenActorMissingOrNotUserRole() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();

        MockHttpState missingGet = new MockHttpState();
        missingGet.method = "GET";
        new ExpenseServlet(service).doGet(missingGet.requestProxy(), missingGet.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, missingGet.status);

        Admin admin = new Admin(1, "Admin", "admin@example.com", "hash");
        MockHttpState adminPost = authenticatedState(admin, "POST");
        adminPost.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        adminPost.params.put("action", "add");
        new ExpenseServlet(service).doPost(adminPost.requestProxy(), adminPost.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, adminPost.status);
        assertTrue(service.calls.isEmpty());
    }

    @Test
    void returns500WhenDataAccessExceptionThrown() throws Exception {
        RecordingExpenseService service = new RecordingExpenseService();
        service.toThrow = new DataAccessException("DB error", new RuntimeException("boom"));

        MockHttpState state = authenticatedState(userActor(11), "GET");
        new ExpenseServlet(service).doGet(state.requestProxy(), state.responseProxy());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, state.status);
    }
}
