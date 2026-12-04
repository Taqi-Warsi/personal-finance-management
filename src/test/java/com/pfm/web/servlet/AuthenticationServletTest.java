package com.pfm.web.servlet;

import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Role;
import com.pfm.model.User;
import com.pfm.service.AuthenticationService;
import com.pfm.web.security.CsrfTokenManager;
import com.pfm.web.security.SessionActorResolver;
import com.pfm.web.util.HtmlEscaper;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationServletTest {

    @Test
    void login_validCredentials_rotatesSessionAndCsrfAndStoresOnlyUserId() throws Exception {
        User user = new User(42, "Alice", "alice@pfm-test.local", "pbkdf2_sha256:v1:600000:salt:hash");
        AuthenticationService authService = new AuthenticationService(new UserDao()) {
            @Override
            public AppUser authenticate(String email, String password) {
                assertEquals("alice@pfm-test.local", email);
                assertEquals("SecretPass#1", password);
                return user;
            }
        };

        AuthenticationServlet servlet = new AuthenticationServlet(authService);
        MockSession session = new MockSession("initial-sid");
        String initialCsrf = CsrfTokenManager.rotateToken(session.proxy());

        Map<String, String> params = Map.of(
                "email", " alice@pfm-test.local ",
                "password", "SecretPass#1",
                "_csrf", initialCsrf);
        MockHttpState state = new MockHttpState("/login", params, session);

        servlet.doPost(state.request(), state.response());

        assertEquals("rotated-initial-sid", session.id);
        assertEquals(42, session.attributes.get(SessionActorResolver.SESSION_USER_ID));
        assertEquals(2, session.attributes.size());
        assertFalse(session.attributes.values().stream().anyMatch(v -> v instanceof AppUser));
        assertNotEquals(initialCsrf, session.attributes.get(CsrfTokenManager.SESSION_TOKEN_ATTR));
        assertEquals("/pfm/", state.redirectLocation.get());
    }

    @Test
    void login_invalidCredentials_returns401GenericMessageWithoutSettingSessionUser() throws Exception {
        AuthenticationService authService = new AuthenticationService(new UserDao()) {
            @Override
            public AppUser authenticate(String email, String password) {
                throw new UnauthorizedAccessException("Invalid email or password");
            }
        };

        AuthenticationServlet servlet = new AuthenticationServlet(authService);
        MockSession session = new MockSession("sid-1");
        String csrf = CsrfTokenManager.rotateToken(session.proxy());

        Map<String, String> params = Map.of(
                "email", "bad@pfm-test.local",
                "password", "WrongPass#1",
                "_csrf", csrf);
        MockHttpState state = new MockHttpState("/login", params, session);

        servlet.doPost(state.request(), state.response());

        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, state.status.get());
        assertEquals("sid-1", session.id);
        assertNull(session.attributes.get(SessionActorResolver.SESSION_USER_ID));
        assertEquals("Invalid email or password", state.requestAttributes.get("errorMessage"));
        assertEquals("/WEB-INF/views/auth/login.jsp", state.forwardedView.get());
    }

    @Test
    void register_forcesUserRoleRejectsDuplicateSafelyAndRedirectsOnSuccess() throws Exception {
        AtomicReference<Role> registeredRole = new AtomicReference<>();
        AuthenticationService authService = new AuthenticationService(new UserDao()) {
            @Override
            public AppUser register(String name, String email, String rawPassword) {
                registeredRole.set(Role.USER);
                if ("dup@pfm-test.local".equals(email)) {
                    throw new DataAccessException("Duplicate", new SQLException("Duplicate entry", "23000", 1062));
                }
                return new User(99, name, email, "hashed");
            }
        };

        AuthenticationServlet servlet = new AuthenticationServlet(authService);
        MockSession session = new MockSession("reg-sid");
        String csrf = CsrfTokenManager.rotateToken(session.proxy());

        // Attempt privilege escalation via forged role & userId params -> ignored, Role.USER enforced
        Map<String, String> validParams = Map.of(
                "name", "Bob",
                "email", "bob@pfm-test.local",
                "password", "StrongPass#1",
                "role", "ADMIN",
                "userId", "1",
                "_csrf", csrf);
        MockHttpState okState = new MockHttpState("/register", validParams, session);
        servlet.doPost(okState.request(), okState.response());

        assertEquals(Role.USER, registeredRole.get());
        assertEquals("/pfm/login?registered=1", okState.redirectLocation.get());

        // Duplicate email returns 409 without leaking SQL message
        Map<String, String> dupParams = Map.of(
                "name", "Bob",
                "email", "dup@pfm-test.local",
                "password", "StrongPass#1",
                "_csrf", csrf);
        MockHttpState dupState = new MockHttpState("/register", dupParams, session);
        servlet.doPost(dupState.request(), dupState.response());

        assertEquals(HttpServletResponse.SC_CONFLICT, dupState.status.get());
        assertEquals("An account with that email already exists.", dupState.requestAttributes.get("errorMessage"));
        assertEquals("/WEB-INF/views/auth/register.jsp", dupState.forwardedView.get());
    }

    @Test
    void logout_postInvalidatesSessionAndGetRejectedWith405() throws Exception {
        AuthenticationServlet servlet = new AuthenticationServlet(new AuthenticationService(new UserDao()));
        MockSession session = new MockSession("auth-sid");
        session.attributes.put(SessionActorResolver.SESSION_USER_ID, 42);
        String csrf = CsrfTokenManager.rotateToken(session.proxy());

        // GET /logout -> 405
        MockHttpState getState = new MockHttpState("/logout", Map.of(), session);
        servlet.doGet(getState.request(), getState.response());
        assertEquals(HttpServletResponse.SC_METHOD_NOT_ALLOWED, getState.errorStatus.get());
        assertFalse(session.invalidated);

        // POST /logout with valid CSRF -> invalidates session and redirects
        MockHttpState postState = new MockHttpState("/logout", Map.of("_csrf", csrf), session);
        servlet.doPost(postState.request(), postState.response());
        assertTrue(session.invalidated);
        assertEquals("/pfm/login?loggedOut=1", postState.redirectLocation.get());
    }

    @Test
    void postMutations_missingOrInvalidCsrf_rejectedWith403() throws Exception {
        AtomicBoolean authCalled = new AtomicBoolean(false);
        AuthenticationService authService = new AuthenticationService(new UserDao()) {
            @Override
            public AppUser authenticate(String email, String password) {
                authCalled.set(true);
                return null;
            }
        };
        AuthenticationServlet servlet = new AuthenticationServlet(authService);
        MockSession session = new MockSession("csrf-sid");
        CsrfTokenManager.rotateToken(session.proxy());

        for (String path : new String[]{"/login", "/register", "/logout"}) {
            MockHttpState missing = new MockHttpState(path, Map.of(), session);
            servlet.doPost(missing.request(), missing.response());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, missing.errorStatus.get());

            MockHttpState wrong = new MockHttpState(path, Map.of("_csrf", "wrong-token"), session);
            servlet.doPost(wrong.request(), wrong.response());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, wrong.errorStatus.get());
        }
        assertFalse(authCalled.get());
        assertFalse(session.invalidated);
    }

    @Test
    void sessionActorResolverAndHealthServlet_persistedLookupAndDbOutageBehavior() throws Exception {
        User persisted = new User(7, "<script>Alice</script>", "a@pfm-test.local", "hash");
        AtomicReference<User> dbUser = new AtomicReference<>(persisted);
        AtomicBoolean throwDbError = new AtomicBoolean(false);

        UserDao stubDao = new UserDao() {
            @Override
            public AppUser findById(int id) {
                if (throwDbError.get()) {
                    throw new DataAccessException("DB offline", new SQLException("Connection refused"));
                }
                User u = dbUser.get();
                return (u != null && u.getId() == id) ? u : null;
            }
        };

        SessionActorResolver resolver = new SessionActorResolver(stubDao);
        HealthServlet healthServlet = new HealthServlet(resolver);

        // /health -> 200 OK
        MockHttpState healthState = new MockHttpState("/health", Map.of(), null);
        healthServlet.doGet(healthState.request(), healthState.response());
        assertEquals(HttpServletResponse.SC_OK, healthState.status.get());
        assertEquals("OK", healthState.responseBody.toString());

        // Valid persisted user -> attributes set without exposing passwordHash
        MockSession session = new MockSession("home-sid");
        session.attributes.put(SessionActorResolver.SESSION_USER_ID, 7);
        MockHttpState homeState = new MockHttpState("", Map.of(), session);
        healthServlet.doGet(homeState.request(), homeState.response());
        assertEquals("<script>Alice</script>", homeState.requestAttributes.get("currentUserName"));
        assertEquals("USER", homeState.requestAttributes.get("currentUserRole"));
        assertEquals("/WEB-INF/views/home.jsp", homeState.forwardedView.get());
        assertEquals("&lt;script&gt;Alice&lt;/script&gt;", HtmlEscaper.escape("<script>Alice</script>"));

        // DB outage -> must NOT invalidate session, returns 500 safely
        throwDbError.set(true);
        MockHttpState outageState = new MockHttpState("", Map.of(), session);
        healthServlet.doGet(outageState.request(), outageState.response());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, outageState.errorStatus.get());
        assertFalse(session.invalidated);

        // User genuinely deleted -> session invalidated
        throwDbError.set(false);
        dbUser.set(null);
        MockHttpState deletedState = new MockHttpState("", Map.of(), session);
        healthServlet.doGet(deletedState.request(), deletedState.response());
        assertTrue(session.invalidated);
        assertEquals("/WEB-INF/views/home.jsp", deletedState.forwardedView.get());
    }

    private static final class MockSession {
        String id;
        final Map<String, Object> attributes = new HashMap<>();
        boolean invalidated;

        MockSession(String id) {
            this.id = id;
        }

        HttpSession proxy() {
            return (HttpSession) Proxy.newProxyInstance(
                    HttpSession.class.getClassLoader(),
                    new Class<?>[]{HttpSession.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getId" -> id;
                        case "getAttribute" -> attributes.get((String) args[0]);
                        case "setAttribute" -> {
                            attributes.put((String) args[0], args[1]);
                            yield null;
                        }
                        case "invalidate" -> {
                            invalidated = true;
                            attributes.clear();
                            yield null;
                        }
                        default -> null;
                    });
        }
    }

    private static final class MockHttpState {
        final String servletPath;
        final Map<String, String> params;
        final MockSession session;
        final Map<String, Object> requestAttributes = new HashMap<>();
        final AtomicInteger status = new AtomicInteger(200);
        final AtomicInteger errorStatus = new AtomicInteger(0);
        final AtomicReference<String> redirectLocation = new AtomicReference<>();
        final AtomicReference<String> forwardedView = new AtomicReference<>();
        final StringWriter responseBody = new StringWriter();

        MockHttpState(String servletPath, Map<String, String> params, MockSession session) {
            this.servletPath = servletPath;
            this.params = params;
            this.session = session;
        }

        HttpServletRequest request() {
            return (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getServletPath" -> servletPath;
                        case "getContextPath" -> "/pfm";
                        case "getParameter" -> params.get((String) args[0]);
                        case "getSession" -> {
                            boolean create = args == null || args.length == 0 || (Boolean) args[0];
                            yield (session != null && (!session.invalidated || create)) ? session.proxy() : null;
                        }
                        case "changeSessionId" -> {
                            if (session != null) {
                                session.id = "rotated-" + session.id;
                                yield session.id;
                            }
                            yield null;
                        }
                        case "setAttribute" -> {
                            requestAttributes.put((String) args[0], args[1]);
                            yield null;
                        }
                        case "getAttribute" -> requestAttributes.get((String) args[0]);
                        case "getRequestDispatcher" -> (RequestDispatcher) Proxy.newProxyInstance(
                                RequestDispatcher.class.getClassLoader(),
                                new Class<?>[]{RequestDispatcher.class},
                                (dProxy, dMethod, dArgs) -> {
                                    if ("forward".equals(dMethod.getName())) {
                                        forwardedView.set((String) args[0]);
                                    }
                                    return null;
                                });
                        default -> null;
                    });
        }

        HttpServletResponse response() {
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "setStatus" -> {
                            status.set((Integer) args[0]);
                            yield null;
                        }
                        case "sendError" -> {
                            errorStatus.set((Integer) args[0]);
                            yield null;
                        }
                        case "sendRedirect" -> {
                            redirectLocation.set((String) args[0]);
                            yield null;
                        }
                        case "getWriter" -> new PrintWriter(responseBody, true);
                        default -> null;
                    });
        }
    }
}
