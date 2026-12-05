package com.pfm.web.servlet;

import com.pfm.dao.FeedbackDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.Feedback;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Role;
import com.pfm.model.User;
import com.pfm.service.AuthenticationService;
import com.pfm.service.FeedbackService;
import com.pfm.web.filter.AuthenticationFilter;
import com.pfm.web.security.CsrfTokenManager;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminServletTest {

    private static final String CONTEXT_PATH = "/pfm";
    private static final String DASHBOARD_JSP = "/WEB-INF/views/admin/dashboard.jsp";

    private static final class RecordingFeedbackService extends FeedbackService {
        AppUser lastActor;
        int lastFeedbackId = -1;
        String lastStatus;
        final List<String> calls = new ArrayList<>();
        List<Feedback> feedbackToReturn = new ArrayList<>();
        RuntimeException toThrow;
        RuntimeException mutationToThrow;

        RecordingFeedbackService() {
            super(new FeedbackDao(), new UserDao());
        }

        @Override
        public List<Feedback> getAllFeedback(AppUser actor) {
            calls.add("getAllFeedback");
            lastActor = actor;
            if (toThrow != null) throw toThrow;
            return feedbackToReturn;
        }

        @Override
        public List<Feedback> getFeedbackByStatus(AppUser actor, String status) {
            calls.add("getFeedbackByStatus");
            lastActor = actor;
            lastStatus = status;
            if (toThrow != null) throw toThrow;
            return feedbackToReturn;
        }

        @Override
        public Feedback updateFeedbackStatus(AppUser actor, int feedbackId, String newStatus) {
            calls.add("updateFeedbackStatus");
            lastActor = actor;
            lastFeedbackId = feedbackId;
            lastStatus = newStatus;
            if (mutationToThrow != null) throw mutationToThrow;
            if (toThrow != null) throw toThrow;
            Feedback f = new Feedback(feedbackId, 10, "Ticket");
            f.setStatus(newStatus);
            return f;
        }
    }

    private static final class RecordingAuthService extends AuthenticationService {
        AppUser lastActor;
        String lastName;
        String lastEmail;
        String lastPassword;
        Role lastRole;
        final List<String> calls = new ArrayList<>();
        RuntimeException toThrow;

        RecordingAuthService() {
            super(new UserDao());
        }

        @Override
        public AppUser createAccount(AppUser actor, String name, String email, String rawPassword, Role role) {
            calls.add("createAccount");
            lastActor = actor;
            lastName = name;
            lastEmail = email;
            lastPassword = rawPassword;
            lastRole = role;
            if (toThrow != null) throw toThrow;
            return role == Role.ADVISOR
                    ? new FinancialAdvisor(50, name, email, "hashed")
                    : new User(50, name, email, "hashed");
        }
    }

    private static final class MockHttpState {
        String method = "GET";
        String requestUri = CONTEXT_PATH + "/admin/dashboard";
        final Map<String, String> params = new HashMap<>();
        final Map<String, Object> reqAttrs = new HashMap<>();
        final Map<String, Object> sessionAttrs = new HashMap<>();
        int status = HttpServletResponse.SC_OK;
        String errorMessage;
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
                        case "setAttribute" -> { sessionAttrs.put((String) args[0], args[1]); yield null; }
                        case "removeAttribute" -> { sessionAttrs.remove((String) args[0]); yield null; }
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
                        case "setAttribute" -> { reqAttrs.put((String) args[0], args[1]); yield null; }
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
                        case "setStatus" -> { status = (Integer) args[0]; yield null; }
                        case "getStatus" -> status;
                        case "sendRedirect" -> {
                            status = HttpServletResponse.SC_FOUND;
                            redirectedTo = (String) args[0];
                            yield null;
                        }
                        case "sendError" -> {
                            status = (Integer) args[0];
                            if (args.length > 1) errorMessage = (String) args[1];
                            yield null;
                        }
                        default -> null;
                    });
        }
    }

    private static Admin adminActor(int id) {
        return new Admin(id, "Admin", "admin@example.com", "hash");
    }

    private static MockHttpState authenticatedState(AppUser actor, String method) {
        MockHttpState state = new MockHttpState();
        state.method = method;
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, actor);
        state.sessionAttrs.put(CsrfTokenManager.SESSION_TOKEN_ATTR, "valid-csrf-token");
        return state;
    }

    @Test
    void doGetListsAllFeedbackByDefaultWithoutMutating() throws Exception {
        RecordingFeedbackService fbSvc = new RecordingFeedbackService();
        RecordingAuthService authSvc = new RecordingAuthService();
        Admin admin = adminActor(1);
        Feedback fb = new Feedback(3, 10, "Need dark mode");
        fbSvc.feedbackToReturn = List.of(fb);

        MockHttpState state = authenticatedState(admin, "GET");
        new AdminServlet(fbSvc, authSvc).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(DASHBOARD_JSP, state.forwardedTo);
        assertEquals(List.of("getAllFeedback"), fbSvc.calls);
        assertEquals(admin, fbSvc.lastActor);
        assertTrue(authSvc.calls.isEmpty());
        assertEquals(List.of(fb), state.reqAttrs.get("feedbackList"));
        assertNotNull(state.reqAttrs.get(CsrfTokenManager.REQUEST_TOKEN_ATTR));
    }

    @Test
    void doGetFiltersByValidStatusAndRejectsInvalidStatusWith400() throws Exception {
        Admin admin = adminActor(1);

        RecordingFeedbackService validSvc = new RecordingFeedbackService();
        MockHttpState validState = authenticatedState(admin, "GET");
        validState.params.put("status", "in_progress");
        new AdminServlet(validSvc, new RecordingAuthService()).doGet(validState.requestProxy(), validState.responseProxy());
        assertEquals(HttpServletResponse.SC_OK, validState.status);
        assertEquals(List.of("getFeedbackByStatus"), validSvc.calls);
        assertEquals("IN_PROGRESS", validSvc.lastStatus);
        assertEquals("IN_PROGRESS", validState.reqAttrs.get("filterStatus"));

        RecordingFeedbackService invalidSvc = new RecordingFeedbackService();
        MockHttpState invalidState = authenticatedState(admin, "GET");
        invalidState.params.put("status", "CLOSED");
        new AdminServlet(invalidSvc, new RecordingAuthService()).doGet(invalidState.requestProxy(), invalidState.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, invalidState.status);
        assertFalse(invalidSvc.calls.contains("getFeedbackByStatus"));
        assertNotNull(invalidState.reqAttrs.get("errorMessage"));
    }

    @Test
    void deniesMissingActorAndWrongRolesWith403() throws Exception {
        RecordingFeedbackService fbSvc = new RecordingFeedbackService();
        RecordingAuthService authSvc = new RecordingAuthService();

        MockHttpState missing = new MockHttpState();
        new AdminServlet(fbSvc, authSvc).doGet(missing.requestProxy(), missing.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, missing.status);
        assertTrue(fbSvc.calls.isEmpty());

        for (AppUser badActor : List.of(
                new User(10, "User", "u@example.com", "hash"),
                new FinancialAdvisor(5, "Advisor", "adv@example.com", "hash"))) {
            MockHttpState wrongPost = authenticatedState(badActor, "POST");
            wrongPost.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
            wrongPost.params.put("action", "createAccount");
            new AdminServlet(fbSvc, authSvc).doPost(wrongPost.requestProxy(), wrongPost.responseProxy());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, wrongPost.status);
            assertTrue(fbSvc.calls.isEmpty());
            assertTrue(authSvc.calls.isEmpty());
        }
    }

    @Test
    void doPostUpdateFeedbackStatusIgnoresSubmittedAdminIdAndRedirects() throws Exception {
        RecordingFeedbackService fbSvc = new RecordingFeedbackService();
        Admin admin = adminActor(1);
        MockHttpState state = authenticatedState(admin, "POST");
        state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        state.params.put("action", "updateFeedbackStatus");
        state.params.put("adminId", "999");
        state.params.put("feedbackId", "12");
        state.params.put("status", "resolved");

        new AdminServlet(fbSvc, new RecordingAuthService()).doPost(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FOUND, state.status);
        assertEquals(CONTEXT_PATH + "/admin/dashboard?statusUpdated=1", state.redirectedTo);
        assertEquals(List.of("updateFeedbackStatus"), fbSvc.calls);
        assertEquals(admin, fbSvc.lastActor);
        assertEquals(12, fbSvc.lastFeedbackId);
        assertEquals("RESOLVED", fbSvc.lastStatus);
    }

    @Test
    void doPostCreateAccountSupportsUserAndAdvisorAndRejectsAdminRole() throws Exception {
        Admin admin = adminActor(1);

        for (Role role : List.of(Role.USER, Role.ADVISOR)) {
            RecordingAuthService authSvc = new RecordingAuthService();
            MockHttpState state = authenticatedState(admin, "POST");
            state.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
            state.params.put("action", "createAccount");
            state.params.put("adminId", "999");
            state.params.put("name", "New Person");
            state.params.put("email", "new@example.com");
            state.params.put("password", "StrongPass!123");
            state.params.put("role", role.name());

            new AdminServlet(new RecordingFeedbackService(), authSvc)
                    .doPost(state.requestProxy(), state.responseProxy());

            assertEquals(HttpServletResponse.SC_FOUND, state.status);
            assertEquals(CONTEXT_PATH + "/admin/dashboard?accountCreated=1", state.redirectedTo);
            assertEquals(List.of("createAccount"), authSvc.calls);
            assertEquals(admin, authSvc.lastActor);
            assertEquals(role, authSvc.lastRole);
        }

        RecordingAuthService blockedAuthSvc = new RecordingAuthService();
        MockHttpState adminCreate = authenticatedState(admin, "POST");
        adminCreate.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        adminCreate.params.put("action", "createAccount");
        adminCreate.params.put("name", "Rogue Admin");
        adminCreate.params.put("email", "rogue@example.com");
        adminCreate.params.put("password", "SecretPass!123");
        adminCreate.params.put("role", "ADMIN");

        new AdminServlet(new RecordingFeedbackService(), blockedAuthSvc)
                .doPost(adminCreate.requestProxy(), adminCreate.responseProxy());

        assertEquals(HttpServletResponse.SC_BAD_REQUEST, adminCreate.status);
        assertTrue(blockedAuthSvc.calls.isEmpty());
        assertNull(adminCreate.reqAttrs.get("password"));
        assertNull(adminCreate.reqAttrs.get("formPassword"));
    }

    @Test
    void doPostRejectsMissingAndInvalidCsrfForBothActions() throws Exception {
        Admin admin = adminActor(1);
        for (String action : List.of("updateFeedbackStatus", "createAccount")) {
            for (String token : new String[]{null, "wrong-token"}) {
                RecordingFeedbackService fbSvc = new RecordingFeedbackService();
                RecordingAuthService authSvc = new RecordingAuthService();
                MockHttpState state = authenticatedState(admin, "POST");
                state.params.put("action", action);
                if (token != null) {
                    state.params.put(CsrfTokenManager.FORM_PARAM, token);
                }
                new AdminServlet(fbSvc, authSvc).doPost(state.requestProxy(), state.responseProxy());
                assertEquals(HttpServletResponse.SC_FORBIDDEN, state.status);
                assertTrue(fbSvc.calls.isEmpty());
                assertTrue(authSvc.calls.isEmpty());
                assertNull(state.redirectedTo);
            }
        }
    }

    @Test
    void doPostRejectsInvalidFeedbackIdMissingParamsAndBadAction() throws Exception {
        Admin admin = adminActor(1);

        MockHttpState badId = authenticatedState(admin, "POST");
        badId.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badId.params.put("action", "updateFeedbackStatus");
        badId.params.put("feedbackId", "abc");
        badId.params.put("status", "OPEN");
        new AdminServlet(new RecordingFeedbackService(), new RecordingAuthService())
                .doPost(badId.requestProxy(), badId.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badId.status);

        MockHttpState badAction = authenticatedState(admin, "POST");
        badAction.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badAction.params.put("action", "deleteUser");
        new AdminServlet(new RecordingFeedbackService(), new RecordingAuthService())
                .doPost(badAction.requestProxy(), badAction.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badAction.status);
    }

    @Test
    void handlesUnauthorizedDataAccessDuplicateEmailAndUnexpectedExceptionsSafely() throws Exception {
        Admin admin = adminActor(1);

        RecordingFeedbackService unauthSvc = new RecordingFeedbackService();
        unauthSvc.mutationToThrow = new UnauthorizedAccessException("Denied");
        MockHttpState unauthState = authenticatedState(admin, "POST");
        unauthState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        unauthState.params.put("action", "updateFeedbackStatus");
        unauthState.params.put("feedbackId", "1");
        unauthState.params.put("status", "OPEN");
        new AdminServlet(unauthSvc, new RecordingAuthService())
                .doPost(unauthState.requestProxy(), unauthState.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, unauthState.status);

        RecordingFeedbackService getSqlSvc = new RecordingFeedbackService();
        getSqlSvc.toThrow = new DataAccessException("SELECT * FROM feedback secret_sql", new RuntimeException("SQL"));
        MockHttpState getSql = authenticatedState(admin, "GET");
        new AdminServlet(getSqlSvc, new RecordingAuthService())
                .doGet(getSql.requestProxy(), getSql.responseProxy());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, getSql.status);
        assertFalse(getSql.errorMessage.contains("secret_sql"));

        RecordingAuthService dupAuth = new RecordingAuthService();
        dupAuth.toThrow = new DataAccessException("Duplicate", new SQLException("Dup", "23000", 1062));
        MockHttpState dupState = authenticatedState(admin, "POST");
        dupState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        dupState.params.put("action", "createAccount");
        dupState.params.put("name", "Dup");
        dupState.params.put("email", "dup@example.com");
        dupState.params.put("password", "StrongPass!123");
        dupState.params.put("role", "ADVISOR");
        new AdminServlet(new RecordingFeedbackService(), dupAuth)
                .doPost(dupState.requestProxy(), dupState.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, dupState.status);
        assertEquals("An account with that email already exists.", dupState.reqAttrs.get("errorMessage"));

        RecordingAuthService crashAuth = new RecordingAuthService();
        crashAuth.toThrow = new IllegalStateException("internal-secret-state");
        MockHttpState crashState = authenticatedState(admin, "POST");
        crashState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        crashState.params.put("action", "createAccount");
        crashState.params.put("name", "Crash");
        crashState.params.put("email", "crash@example.com");
        crashState.params.put("password", "StrongPass!123");
        crashState.params.put("role", "USER");
        new AdminServlet(new RecordingFeedbackService(), crashAuth)
                .doPost(crashState.requestProxy(), crashState.responseProxy());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, crashState.status);
        assertFalse(crashState.errorMessage.contains("internal-secret-state"));
    }

    @Test
    void dashboardAndHomeJspsHaveCsrfEscapingAndRoleNavigation() throws Exception {
        String dashboard = Files.readString(Path.of("src/main/webapp/WEB-INF/views/admin/dashboard.jsp"));
        assertTrue(dashboard.contains("HtmlEscaper.escape(fb.getMessage())"));
        assertFalse(dashboard.contains("passwordHash"));
        assertFalse(dashboard.contains("<option value=\"ADMIN\""));
        long postForms = dashboard.lines().filter(l -> l.contains("method=\"post\"")).count();
        long csrfInputs = dashboard.lines().filter(l -> l.contains("name=\"_csrf\"")).count();
        assertEquals(2, postForms);
        assertEquals(2, csrfInputs);

        String home = Files.readString(Path.of("src/main/webapp/WEB-INF/views/home.jsp"));
        assertTrue(home.contains("/admin/dashboard"));
        assertTrue(home.contains("/advisor/advice"));
        assertTrue(home.contains("/user/expenses"));
        assertTrue(home.contains("/user/budgets"));
        assertTrue(home.contains("/user/goals"));
        assertTrue(home.contains("/user/reports"));
    }
}
