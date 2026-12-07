package com.pfm.web.servlet;

import com.pfm.dao.FeedbackDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.Feedback;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.User;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserFeedbackServletTest {

    private static final String CONTEXT_PATH = "/pfm";
    private static final String FEEDBACK_JSP = "/WEB-INF/views/user/feedback.jsp";

    private static final class RecordingFeedbackService extends FeedbackService {
        AppUser lastActor;
        String lastMessage;
        final List<String> calls = new ArrayList<>();
        List<Feedback> feedbackToReturn = new ArrayList<>();
        RuntimeException toThrow;
        RuntimeException mutationToThrow;

        RecordingFeedbackService() {
            super(new FeedbackDao(), new UserDao());
        }

        @Override
        public List<Feedback> getUserFeedback(AppUser actor) {
            calls.add("getUserFeedback");
            lastActor = actor;
            if (toThrow != null) throw toThrow;
            return feedbackToReturn;
        }

        @Override
        public Feedback submitFeedback(AppUser actor, String message) {
            calls.add("submitFeedback");
            lastActor = actor;
            lastMessage = message;
            if (mutationToThrow != null) throw mutationToThrow;
            if (toThrow != null) throw toThrow;
            return new Feedback(1, actor.getId(), message);
        }
    }

    private static final class MockHttpState {
        String method = "GET";
        String requestUri = CONTEXT_PATH + "/user/feedback";
        final Map<String, String> params = new HashMap<>();
        final Map<String, Object> reqAttrs = new HashMap<>();
        final Map<String, Object> sessionAttrs = new HashMap<>();
        HttpSession session;
        int status = 200;
        int errorStatus = 0;
        String errorMessage;
        String redirectLocation;
        String forwardedPath;

        MockHttpState() {
            session = createSession();
        }

        String withValidCsrf() {
            String token = CsrfTokenManager.getOrCreateToken(session);
            params.put(CsrfTokenManager.FORM_PARAM, token);
            return token;
        }

        HttpServletRequest request() {
            return (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class[]{HttpServletRequest.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "getMethod" -> method;
                        case "getRequestURI" -> requestUri;
                        case "getContextPath" -> CONTEXT_PATH;
                        case "getParameter" -> params.get((String) args[0]);
                        case "getAttribute" -> reqAttrs.get((String) args[0]);
                        case "setAttribute" -> {
                            reqAttrs.put((String) args[0], args[1]);
                            yield null;
                        }
                        case "getSession" -> {
                            boolean create = args == null || args.length == 0 || (Boolean) args[0];
                            if (session == null && create) {
                                session = createSession();
                            }
                            yield session;
                        }
                        case "getRequestDispatcher" -> (RequestDispatcher) Proxy.newProxyInstance(
                                RequestDispatcher.class.getClassLoader(),
                                new Class[]{RequestDispatcher.class},
                                (dp, dm, dargs) -> {
                                    if ("forward".equals(dm.getName())) {
                                        forwardedPath = (String) args[0];
                                    }
                                    return null;
                                });
                        default -> null;
                    });
        }

        HttpServletResponse response() {
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class[]{HttpServletResponse.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "setStatus" -> {
                            status = (Integer) args[0];
                            yield null;
                        }
                        case "sendError" -> {
                            errorStatus = (Integer) args[0];
                            errorMessage = args.length > 1 ? (String) args[1] : null;
                            yield null;
                        }
                        case "sendRedirect" -> {
                            redirectLocation = (String) args[0];
                            yield null;
                        }
                        default -> null;
                    });
        }

        private HttpSession createSession() {
            return (HttpSession) Proxy.newProxyInstance(
                    HttpSession.class.getClassLoader(),
                    new Class[]{HttpSession.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "getAttribute" -> sessionAttrs.get((String) args[0]);
                        case "setAttribute" -> {
                            sessionAttrs.put((String) args[0], args[1]);
                            yield null;
                        }
                        default -> null;
                    });
        }
    }

    private final User standardUser = new User(10, "Standard User", "user@pfm.local", "hash");
    private final FinancialAdvisor advisor = new FinancialAdvisor(20, "Advisor", "adv@pfm.local", "hash");
    private final Admin admin = new Admin(30, "Admin", "admin@pfm.local", "hash");

    @Test
    void getAndPost_missingOrNonUserActor_returns403WithoutCallingService() throws Exception {
        RecordingFeedbackService feedbackService = new RecordingFeedbackService();
        UserFeedbackServlet servlet = new UserFeedbackServlet(feedbackService);

        for (AppUser nonUser : new AppUser[]{null, advisor, admin}) {
            MockHttpState getState = new MockHttpState();
            if (nonUser != null) {
                getState.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, nonUser);
            }
            servlet.doGet(getState.request(), getState.response());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, getState.errorStatus);
            assertNull(getState.forwardedPath);

            MockHttpState postState = new MockHttpState();
            postState.method = "POST";
            postState.withValidCsrf();
            if (nonUser != null) {
                postState.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, nonUser);
            }
            servlet.doPost(postState.request(), postState.response());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, postState.errorStatus);
            assertNull(postState.redirectLocation);
            assertTrue(feedbackService.calls.isEmpty());
        }
    }

    @Test
    void post_missingOrInvalidCsrf_returns403WithoutCallingService() throws Exception {
        RecordingFeedbackService feedbackService = new RecordingFeedbackService();
        UserFeedbackServlet servlet = new UserFeedbackServlet(feedbackService);

        MockHttpState missingCsrf = new MockHttpState();
        missingCsrf.method = "POST";
        missingCsrf.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);
        missingCsrf.params.put("message", "Add CSV export");

        servlet.doPost(missingCsrf.request(), missingCsrf.response());

        assertEquals(HttpServletResponse.SC_FORBIDDEN, missingCsrf.errorStatus);
        assertTrue(feedbackService.calls.isEmpty());

        MockHttpState wrongCsrf = new MockHttpState();
        wrongCsrf.method = "POST";
        wrongCsrf.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);
        wrongCsrf.withValidCsrf();
        wrongCsrf.params.put(CsrfTokenManager.FORM_PARAM, "tampered-token");
        wrongCsrf.params.put("message", "Add CSV export");

        servlet.doPost(wrongCsrf.request(), wrongCsrf.response());

        assertEquals(HttpServletResponse.SC_FORBIDDEN, wrongCsrf.errorStatus);
        assertTrue(feedbackService.calls.isEmpty());
    }

    @Test
    void get_validUser_loadsFeedbackAndFlashMessage() throws Exception {
        RecordingFeedbackService feedbackService = new RecordingFeedbackService();
        Feedback ticket = new Feedback(5, 10, "Please add dark mode");
        feedbackService.feedbackToReturn = List.of(ticket);
        UserFeedbackServlet servlet = new UserFeedbackServlet(feedbackService);

        MockHttpState state = new MockHttpState();
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);
        state.params.put("submitted", "1");
        // Attacker-supplied userId must be ignored
        state.params.put("userId", "999");

        servlet.doGet(state.request(), state.response());

        assertEquals(0, state.errorStatus);
        assertEquals(List.of("getUserFeedback"), feedbackService.calls);
        assertSame(standardUser, feedbackService.lastActor);
        assertEquals(feedbackService.feedbackToReturn, state.reqAttrs.get("feedbackList"));
        assertEquals("Feedback submitted successfully.", state.reqAttrs.get("successMessage"));
        assertNotNull(state.reqAttrs.get(CsrfTokenManager.REQUEST_TOKEN_ATTR));
        assertEquals(FEEDBACK_JSP, state.forwardedPath);
    }

    @Test
    void post_validFeedback_redirectsPrg() throws Exception {
        RecordingFeedbackService feedbackService = new RecordingFeedbackService();
        UserFeedbackServlet servlet = new UserFeedbackServlet(feedbackService);

        MockHttpState state = new MockHttpState();
        state.method = "POST";
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);
        state.withValidCsrf();
        state.params.put("message", "Great budgeting workflow!");
        state.params.put("userId", "999");

        servlet.doPost(state.request(), state.response());

        assertEquals(0, state.errorStatus);
        assertEquals(List.of("submitFeedback"), feedbackService.calls);
        assertSame(standardUser, feedbackService.lastActor);
        assertEquals("Great budgeting workflow!", feedbackService.lastMessage);
        assertEquals(CONTEXT_PATH + "/user/feedback?submitted=1", state.redirectLocation);
    }

    @Test
    void post_invalidMessage_returns400PreservesFormAndLoadsHistory() throws Exception {
        RecordingFeedbackService feedbackService = new RecordingFeedbackService();
        feedbackService.feedbackToReturn = List.of(new Feedback(2, 10, "Existing ticket"));
        feedbackService.mutationToThrow = new IllegalArgumentException("Feedback message is required");
        UserFeedbackServlet servlet = new UserFeedbackServlet(feedbackService);

        MockHttpState state = new MockHttpState();
        state.method = "POST";
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);
        state.withValidCsrf();
        state.params.put("message", "   ");

        servlet.doPost(state.request(), state.response());

        assertEquals(0, state.errorStatus);
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, state.status);
        assertEquals(List.of("submitFeedback", "getUserFeedback"), feedbackService.calls);
        assertEquals("Feedback message is required", state.reqAttrs.get("errorMessage"));
        assertEquals("", state.reqAttrs.get("formMessage"));
        assertEquals(feedbackService.feedbackToReturn, state.reqAttrs.get("feedbackList"));
        assertNotNull(state.reqAttrs.get(CsrfTokenManager.REQUEST_TOKEN_ATTR));
        assertEquals(FEEDBACK_JSP, state.forwardedPath);
    }

    @Test
    void getAndPost_serviceExceptions_mapToExpectedStatusCodes() throws Exception {
        RecordingFeedbackService feedbackService = new RecordingFeedbackService();
        UserFeedbackServlet servlet = new UserFeedbackServlet(feedbackService);

        feedbackService.toThrow = new UnauthorizedAccessException("Forbidden");
        MockHttpState getForbidden = new MockHttpState();
        getForbidden.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);
        servlet.doGet(getForbidden.request(), getForbidden.response());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, getForbidden.errorStatus);

        feedbackService.toThrow = new DataAccessException("DB error", null);
        MockHttpState getError = new MockHttpState();
        getError.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);
        servlet.doGet(getError.request(), getError.response());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, getError.errorStatus);

        feedbackService.toThrow = null;
        feedbackService.mutationToThrow = new DataAccessException("DB write error", null);
        MockHttpState postError = new MockHttpState();
        postError.method = "POST";
        postError.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);
        postError.withValidCsrf();
        postError.params.put("message", "Valid feedback");
        servlet.doPost(postError.request(), postError.response());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, postError.errorStatus);
    }

    @Test
    void feedbackJsp_existsHasCsrfAndEscapesDynamicOutput() throws Exception {
        Path jsp = Path.of("src/main/webapp/WEB-INF/views/user/feedback.jsp");
        assertTrue(Files.exists(jsp), "feedback.jsp must exist");
        String content = Files.readString(jsp);
        assertTrue(content.contains("HtmlEscaper.escape"), "feedback.jsp must escape dynamic output");
        assertTrue(content.contains("name=\"_csrf\""), "feedback.jsp must include CSRF hidden field");
        assertTrue(content.contains("feedbackList"), "feedback.jsp must reference feedbackList");
    }
}
