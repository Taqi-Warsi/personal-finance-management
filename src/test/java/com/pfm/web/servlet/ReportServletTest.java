package com.pfm.web.servlet;

import com.pfm.dao.BudgetDao;
import com.pfm.dao.ExpenseDao;
import com.pfm.dao.GoalDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.BudgetReportItem;
import com.pfm.model.FinancialReport;
import com.pfm.model.GoalSummary;
import com.pfm.model.User;
import com.pfm.service.ReportService;
import com.pfm.web.filter.AuthenticationFilter;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportServletTest {

    private static final String CONTEXT_PATH = "/pfm";
    private static final String REPORTS_JSP = "/WEB-INF/views/user/reports.jsp";

    private static final class RecordingReportService extends ReportService {
        AppUser lastActor;
        LocalDate lastStartDate;
        LocalDate lastEndDate;
        YearMonth lastMonth;
        final List<String> calls = new ArrayList<>();

        FinancialReport reportToReturn;
        RuntimeException toThrow;

        RecordingReportService() {
            super(new ExpenseDao(), new BudgetDao(), new GoalDao());
        }

        @Override
        public FinancialReport generateUserReport(AppUser actor, LocalDate startDate, LocalDate endDate) {
            calls.add("generateUserReport(range)");
            lastActor = actor;
            lastStartDate = startDate;
            lastEndDate = endDate;
            if (toThrow != null) {
                throw toThrow;
            }
            return reportToReturn != null
                    ? reportToReturn
                    : emptyReport(actor.getId(), startDate, endDate);
        }

        @Override
        public FinancialReport generateUserReport(AppUser actor, YearMonth month) {
            calls.add("generateUserReport(month)");
            lastActor = actor;
            lastMonth = month;
            if (toThrow != null) {
                throw toThrow;
            }
            return reportToReturn != null
                    ? reportToReturn
                    : emptyReport(actor.getId(), month.atDay(1), month.atEndOfMonth());
        }
    }

    private static final class MockHttpState {
        String method = "GET";
        String requestUri = CONTEXT_PATH + "/user/reports";
        final Map<String, String> params = new HashMap<>();
        final Map<String, Object> reqAttrs = new HashMap<>();
        int status = HttpServletResponse.SC_OK;
        String forwardedTo;

        HttpServletRequest requestProxy() {
            return (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "getMethod" -> method;
                        case "getProtocol" -> "HTTP/1.1";
                        case "getContextPath" -> CONTEXT_PATH;
                        case "getRequestURI" -> requestUri;
                        case "getParameter" -> params.get((String) args[0]);
                        case "getAttribute" -> reqAttrs.get((String) args[0]);
                        case "setAttribute" -> {
                            reqAttrs.put((String) args[0], args[1]);
                            yield null;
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

    private static FinancialReport emptyReport(int userId, LocalDate start, LocalDate end) {
        return new FinancialReport(
                userId,
                start,
                end,
                new BigDecimal("0.00"),
                Map.of(),
                Map.of(),
                null,
                List.of(),
                new GoalSummary(0, 0, 0,
                        new BigDecimal("0.00"),
                        new BigDecimal("0.00"),
                        new BigDecimal("0.00"),
                        new BigDecimal("0.00")));
    }

    private static MockHttpState authenticatedState(AppUser actor, String method) {
        MockHttpState state = new MockHttpState();
        state.method = method;
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, actor);
        return state;
    }

    @Test
    void doGetDefaultsToCurrentCalendarMonth() throws Exception {
        RecordingReportService service = new RecordingReportService();
        User alice = userActor(11);
        YearMonth expectedMonth = YearMonth.now();

        MockHttpState state = authenticatedState(alice, "GET");
        new ReportServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(REPORTS_JSP, state.forwardedTo);
        assertEquals(List.of("generateUserReport(month)"), service.calls);
        assertEquals(alice, service.lastActor);
        assertEquals(expectedMonth, service.lastMonth);
        assertEquals(expectedMonth.toString(), state.reqAttrs.get("filterMonth"));
        assertNotNull(state.reqAttrs.get("report"));
    }

    @Test
    void doGetWithExplicitMonthCallsMonthOverload() throws Exception {
        RecordingReportService service = new RecordingReportService();
        User alice = userActor(11);

        MockHttpState state = authenticatedState(alice, "GET");
        state.params.put("month", "2026-10");
        new ReportServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(REPORTS_JSP, state.forwardedTo);
        assertEquals(List.of("generateUserReport(month)"), service.calls);
        assertEquals(YearMonth.of(2026, 10), service.lastMonth);
        assertEquals("2026-10", state.reqAttrs.get("filterMonth"));
    }

    @Test
    void doGetWithCustomDateRangeCallsRangeOverload() throws Exception {
        RecordingReportService service = new RecordingReportService();
        User alice = userActor(11);

        MockHttpState state = authenticatedState(alice, "GET");
        state.params.put("startDate", "2026-10-01");
        state.params.put("endDate", "2026-10-31");
        new ReportServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(REPORTS_JSP, state.forwardedTo);
        assertEquals(List.of("generateUserReport(range)"), service.calls);
        assertEquals(LocalDate.of(2026, 10, 1), service.lastStartDate);
        assertEquals(LocalDate.of(2026, 10, 31), service.lastEndDate);
    }

    @Test
    void doGetRejectsInvalidIncompleteAndAmbiguousFiltersWith400WithoutCallingService() throws Exception {
        User alice = userActor(11);

        List<Map<String, String>> invalidParamSets = List.of(
                Map.of("startDate", "2026-10-31", "endDate", "2026-10-01"),
                Map.of("month", "2026-13"),
                Map.of("month", "+2026-10"),
                Map.of("month", "2026-1"),
                Map.of("startDate", "not-a-date", "endDate", "2026-10-31"),
                Map.of("startDate", "2026-10-01", "endDate", "not-a-date"),
                Map.of("startDate", "2026-10-01"),
                Map.of("endDate", "2026-10-31"),
                Map.of("month", "2026-10", "startDate", "2026-10-01", "endDate", "2026-10-31"),
                Map.of("month", "2026-10", "startDate", "2026-10-01")
        );

        for (Map<String, String> params : invalidParamSets) {
            RecordingReportService service = new RecordingReportService();
            MockHttpState state = authenticatedState(alice, "GET");
            state.params.putAll(params);

            new ReportServlet(service).doGet(state.requestProxy(), state.responseProxy());

            assertEquals(HttpServletResponse.SC_BAD_REQUEST, state.status);
            assertEquals(REPORTS_JSP, state.forwardedTo);
            assertNotNull(state.reqAttrs.get("errorMessage"));
            assertTrue(service.calls.isEmpty());
        }
    }

    @Test
    void doGetRendersEmptyReportWithNullTopCategoryNormally() throws Exception {
        RecordingReportService service = new RecordingReportService();
        User alice = userActor(11);
        service.reportToReturn = emptyReport(11, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

        MockHttpState state = authenticatedState(alice, "GET");
        state.params.put("month", "2026-10");
        new ReportServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(REPORTS_JSP, state.forwardedTo);
        assertEquals(new BigDecimal("0.00"), state.reqAttrs.get("totalExpenses"));
        assertNull(state.reqAttrs.get("topExpenseCategory"));
        assertEquals(Map.of(), state.reqAttrs.get("monthlyExpenses"));
        assertEquals(Map.of(), state.reqAttrs.get("expensesByCategory"));
        assertEquals(List.of(), state.reqAttrs.get("budgetSummaries"));
        assertEquals(0, ((GoalSummary) state.reqAttrs.get("goalSummary")).getTotalGoals());
    }

    @Test
    void doGetExposesPopulatedReportBudgetAndGoalSummaryAttributes() throws Exception {
        RecordingReportService service = new RecordingReportService();
        User alice = userActor(11);
        BudgetReportItem item = new BudgetReportItem(
                "Food", "2026-10",
                new BigDecimal("100.00"),
                new BigDecimal("125.00"),
                new BigDecimal("-25.00"),
                new BigDecimal("125.00"));
        GoalSummary gs = new GoalSummary(
                2, 1, 1,
                new BigDecimal("1000.00"),
                new BigDecimal("600.00"),
                new BigDecimal("400.00"),
                new BigDecimal("60.00"));
        FinancialReport populated = new FinancialReport(
                11,
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 31),
                new BigDecimal("250.00"),
                Map.of(YearMonth.of(2026, 10), new BigDecimal("250.00")),
                Map.of("Food", new BigDecimal("150.00"), "Travel", new BigDecimal("100.00")),
                "Food",
                List.of(item),
                gs);
        service.reportToReturn = populated;

        MockHttpState state = authenticatedState(alice, "GET");
        state.params.put("month", "2026-10");
        new ReportServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(populated, state.reqAttrs.get("report"));
        assertEquals(new BigDecimal("250.00"), state.reqAttrs.get("totalExpenses"));
        assertEquals("Food", state.reqAttrs.get("topExpenseCategory"));
        assertEquals(List.of(item), state.reqAttrs.get("budgetSummaries"));
        assertEquals(gs, state.reqAttrs.get("goalSummary"));
    }

    @Test
    void returns403OnMissingActorWrongRoleAndUnauthorizedAccess() throws Exception {
        RecordingReportService service = new RecordingReportService();

        MockHttpState missing = new MockHttpState();
        new ReportServlet(service).doGet(missing.requestProxy(), missing.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, missing.status);
        assertTrue(service.calls.isEmpty());

        Admin admin = new Admin(1, "Admin", "admin@example.com", "hash");
        MockHttpState wrongRole = authenticatedState(admin, "GET");
        new ReportServlet(service).doGet(wrongRole.requestProxy(), wrongRole.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, wrongRole.status);
        assertTrue(service.calls.isEmpty());

        RecordingReportService unauthService = new RecordingReportService();
        unauthService.toThrow = new UnauthorizedAccessException("Forbidden");
        MockHttpState unauth = authenticatedState(userActor(11), "GET");
        new ReportServlet(unauthService).doGet(unauth.requestProxy(), unauth.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, unauth.status);
    }

    @Test
    void returns500WhenDataAccessExceptionThrown() throws Exception {
        RecordingReportService service = new RecordingReportService();
        service.toThrow = new DataAccessException("DB error", new RuntimeException("boom"));

        MockHttpState state = authenticatedState(userActor(11), "GET");
        new ReportServlet(service).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, state.status);
    }

    @Test
    void rejectsUnsupportedPostWith405WithoutCallingService() throws Exception {
        RecordingReportService service = new RecordingReportService();
        MockHttpState state = authenticatedState(userActor(11), "POST");

        new ReportServlet(service).service(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_METHOD_NOT_ALLOWED, state.status);
        assertTrue(service.calls.isEmpty());
    }
}
