package com.pfm.web.servlet;

import com.pfm.dao.AdviceDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Admin;
import com.pfm.model.Advice;
import com.pfm.model.AppUser;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.User;
import com.pfm.service.AdviceService;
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

class UserAdviceServletTest {

    private static final String CONTEXT_PATH = "/pfm";
    private static final String ADVICE_JSP = "/WEB-INF/views/user/advice.jsp";

    private static final class RecordingAdviceService extends AdviceService {
        AppUser lastActor;
        final List<String> calls = new ArrayList<>();
        List<Advice> adviceToReturn = new ArrayList<>();
        RuntimeException toThrow;

        RecordingAdviceService() {
            super(new AdviceDao(), new UserDao());
        }

        @Override
        public List<Advice> getAdviceForUser(AppUser actor) {
            calls.add("getAdviceForUser");
            lastActor = actor;
            if (toThrow != null) throw toThrow;
            return adviceToReturn;
        }
    }

    private static final class MockHttpState {
        String method = "GET";
        String requestUri = CONTEXT_PATH + "/user/advice";
        final Map<String, String> params = new HashMap<>();
        final Map<String, Object> reqAttrs = new HashMap<>();
        final Map<String, Object> sessionAttrs = new HashMap<>();
        HttpSession session;
        int status = 200;
        int errorStatus = 0;
        String errorMessage;
        String redirectLocation;
        String forwardedPath;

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
    void get_missingOrNonUserActor_returns403WithoutCallingService() throws Exception {
        RecordingAdviceService adviceService = new RecordingAdviceService();
        UserAdviceServlet servlet = new UserAdviceServlet(adviceService);

        for (AppUser nonUser : new AppUser[]{null, advisor, admin}) {
            MockHttpState state = new MockHttpState();
            if (nonUser != null) {
                state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, nonUser);
            }
            servlet.doGet(state.request(), state.response());

            assertEquals(HttpServletResponse.SC_FORBIDDEN, state.errorStatus);
            assertNull(state.forwardedPath);
            assertTrue(adviceService.calls.isEmpty());
        }
    }

    @Test
    void get_validUser_loadsAdviceAndForwardsToJsp() throws Exception {
        RecordingAdviceService adviceService = new RecordingAdviceService();
        Advice sample = new Advice(1, 20, 10, "Increase emergency fund to 6 months.");
        adviceService.adviceToReturn = List.of(sample);
        UserAdviceServlet servlet = new UserAdviceServlet(adviceService);

        MockHttpState state = new MockHttpState();
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);
        // Even if an attacker passes userId=999, servlet must ignore it and use actor
        state.params.put("userId", "999");

        servlet.doGet(state.request(), state.response());

        assertEquals(0, state.errorStatus);
        assertEquals(List.of("getAdviceForUser"), adviceService.calls);
        assertSame(standardUser, adviceService.lastActor);
        assertEquals(adviceService.adviceToReturn, state.reqAttrs.get("adviceList"));
        assertNotNull(state.reqAttrs.get(CsrfTokenManager.REQUEST_TOKEN_ATTR));
        assertEquals(ADVICE_JSP, state.forwardedPath);
    }

    @Test
    void get_serviceUnauthorized_returns403() throws Exception {
        RecordingAdviceService adviceService = new RecordingAdviceService();
        adviceService.toThrow = new UnauthorizedAccessException("Forbidden");
        UserAdviceServlet servlet = new UserAdviceServlet(adviceService);

        MockHttpState state = new MockHttpState();
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);

        servlet.doGet(state.request(), state.response());

        assertEquals(HttpServletResponse.SC_FORBIDDEN, state.errorStatus);
        assertNull(state.forwardedPath);
    }

    @Test
    void get_serviceDataAccessException_returns500() throws Exception {
        RecordingAdviceService adviceService = new RecordingAdviceService();
        adviceService.toThrow = new DataAccessException("DB error", null);
        UserAdviceServlet servlet = new UserAdviceServlet(adviceService);

        MockHttpState state = new MockHttpState();
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, standardUser);

        servlet.doGet(state.request(), state.response());

        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, state.errorStatus);
        assertNull(state.forwardedPath);
    }

    @Test
    void adviceJsp_existsAndEscapesDynamicOutput() throws Exception {
        Path jsp = Path.of("src/main/webapp/WEB-INF/views/user/advice.jsp");
        assertTrue(Files.exists(jsp), "advice.jsp must exist");
        String content = Files.readString(jsp);
        assertTrue(content.contains("HtmlEscaper.escape"), "advice.jsp must escape dynamic output");
        assertTrue(content.contains("adviceList"), "advice.jsp must reference adviceList");
    }
}
