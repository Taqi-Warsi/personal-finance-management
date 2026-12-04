package com.pfm.web.filter;

import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.model.Admin;
import com.pfm.model.AppUser;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.User;
import com.pfm.web.security.SessionActorResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationFilterTest {

    private final User standardUser = new User(10, "Standard User", "user@pfm-test.local", "hash");
    private final FinancialAdvisor advisor = new FinancialAdvisor(20, "Advisor", "adv@pfm-test.local", "hash");
    private final Admin admin = new Admin(30, "Admin", "admin@pfm-test.local", "hash");

    @Test
    void anonymousRequests_protectedRoutesRedirectToLogin() throws Exception {
        AuthenticationFilter filter = filterForUsers(Map.of());

        for (String route : new String[]{"/user/expenses", "/advisor/advice", "/admin/users"}) {
            FilterState state = new FilterState(route, null);
            filter.doFilter(state.request(), state.response(), state.chain());

            assertFalse(state.chainCalled.get(), "Protected route must not pass anonymous request: " + route);
            assertEquals("/pfm/login", state.redirectLocation.get());
            assertEquals(0, state.errorStatus.get());
        }
    }

    @Test
    void roleAccess_matchingRolesAllowedAndMismatchedRolesReturn403() throws Exception {
        AuthenticationFilter filter = filterForUsers(Map.of(
                10, standardUser,
                20, advisor,
                30, admin));

        // USER -> /user/* allowed
        FilterState userOk = new FilterState("/user/expenses", sessionWithUserId(10));
        filter.doFilter(userOk.request(), userOk.response(), userOk.chain());
        assertTrue(userOk.chainCalled.get());
        assertSame(standardUser, userOk.requestAttributes.get(AuthenticationFilter.REQUEST_ACTOR_ATTR));

        // USER -> /admin/* and /advisor/* -> 403
        for (String forbidden : new String[]{"/admin/users", "/advisor/advice"}) {
            FilterState denied = new FilterState(forbidden, sessionWithUserId(10));
            filter.doFilter(denied.request(), denied.response(), denied.chain());
            assertFalse(denied.chainCalled.get());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, denied.errorStatus.get());
            assertNull(denied.redirectLocation.get());
        }

        // ADVISOR -> /advisor/* allowed; /admin/* -> 403
        FilterState advisorOk = new FilterState("/advisor/advice", sessionWithUserId(20));
        filter.doFilter(advisorOk.request(), advisorOk.response(), advisorOk.chain());
        assertTrue(advisorOk.chainCalled.get());
        assertSame(advisor, advisorOk.requestAttributes.get(AuthenticationFilter.REQUEST_ACTOR_ATTR));

        FilterState advisorDenied = new FilterState("/admin/users", sessionWithUserId(20));
        filter.doFilter(advisorDenied.request(), advisorDenied.response(), advisorDenied.chain());
        assertFalse(advisorDenied.chainCalled.get());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, advisorDenied.errorStatus.get());

        // ADMIN -> /admin/* allowed
        FilterState adminOk = new FilterState("/admin/users", sessionWithUserId(30));
        filter.doFilter(adminOk.request(), adminOk.response(), adminOk.chain());
        assertTrue(adminOk.chainCalled.get());
        assertSame(admin, adminOk.requestAttributes.get(AuthenticationFilter.REQUEST_ACTOR_ATTR));
    }

    @Test
    void malformedAndDeletedSessionIdentities_invalidatedAndRedirectedToLogin() throws Exception {
        AuthenticationFilter filter = filterForUsers(Map.of());

        MockSession malformed = new MockSession();
        malformed.attributes.put(SessionActorResolver.SESSION_USER_ID, "ADMIN");
        FilterState malformedState = new FilterState("/user/dashboard", malformed);
        filter.doFilter(malformedState.request(), malformedState.response(), malformedState.chain());

        assertTrue(malformed.invalidated);
        assertFalse(malformedState.chainCalled.get());
        assertEquals("/pfm/login", malformedState.redirectLocation.get());

        MockSession deletedUser = sessionWithUserId(999);
        FilterState deletedState = new FilterState("/user/dashboard", deletedUser);
        filter.doFilter(deletedState.request(), deletedState.response(), deletedState.chain());

        assertTrue(deletedUser.invalidated);
        assertFalse(deletedState.chainCalled.get());
        assertEquals("/pfm/login", deletedState.redirectLocation.get());
    }

    @Test
    void databaseExceptionDuringPersistedResolution_returns500WithoutInvalidatingSession() throws Exception {
        UserDao failingDao = new UserDao() {
            @Override
            public AppUser findById(int id) {
                throw new DataAccessException("DB unavailable", new SQLException("Connection refused"));
            }
        };
        AuthenticationFilter filter = new AuthenticationFilter(new SessionActorResolver(failingDao));
        MockSession session = sessionWithUserId(10);
        FilterState state = new FilterState("/user/dashboard", session);

        filter.doFilter(state.request(), state.response(), state.chain());

        assertFalse(state.chainCalled.get());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, state.errorStatus.get());
        assertFalse(session.invalidated);
    }

    @Test
    void publicRoutesAndDenyByDefaultAndPrefixBoundaries_enforced() throws Exception {
        AuthenticationFilter filter = filterForUsers(Map.of(10, standardUser));

        // Public routes pass without session
        for (String publicRoute : new String[]{"/", "/health", "/login", "/register", "/logout"}) {
            FilterState pub = new FilterState(publicRoute, null);
            filter.doFilter(pub.request(), pub.response(), pub.chain());
            assertTrue(pub.chainCalled.get(), "Public route must be accessible: " + publicRoute);
        }

        // Unclassified / unknown routes & lookalike prefixes denied by default (never match /user/*)
        for (String deniedRoute : new String[]{"/unknown", "/userXYZ", "/userXYZ/test", "/advisor2/home", "/admin_panel"}) {
            FilterState anon = new FilterState(deniedRoute, null);
            filter.doFilter(anon.request(), anon.response(), anon.chain());
            assertFalse(anon.chainCalled.get(), "Unknown route must be denied: " + deniedRoute);
            assertEquals(HttpServletResponse.SC_FORBIDDEN, anon.errorStatus.get());

            FilterState authed = new FilterState(deniedRoute, sessionWithUserId(10));
            filter.doFilter(authed.request(), authed.response(), authed.chain());
            assertFalse(authed.chainCalled.get(), "Lookalike route must not match protected prefix: " + deniedRoute);
            assertEquals(HttpServletResponse.SC_FORBIDDEN, authed.errorStatus.get());
        }
    }

    private static AuthenticationFilter filterForUsers(Map<Integer, AppUser> users) {
        UserDao stubDao = new UserDao() {
            @Override
            public AppUser findById(int id) {
                return users.get(id);
            }
        };
        return new AuthenticationFilter(new SessionActorResolver(stubDao));
    }

    private static MockSession sessionWithUserId(int userId) {
        MockSession s = new MockSession();
        s.attributes.put(SessionActorResolver.SESSION_USER_ID, userId);
        return s;
    }

    private static final class MockSession {
        final Map<String, Object> attributes = new HashMap<>();
        boolean invalidated;

        HttpSession proxy() {
            return (HttpSession) Proxy.newProxyInstance(
                    HttpSession.class.getClassLoader(),
                    new Class<?>[]{HttpSession.class},
                    (proxy, method, args) -> switch (method.getName()) {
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

    private static final class FilterState {
        final String path;
        final MockSession session;
        final Map<String, Object> requestAttributes = new HashMap<>();
        final AtomicBoolean chainCalled = new AtomicBoolean(false);
        final AtomicInteger errorStatus = new AtomicInteger(0);
        final AtomicReference<String> redirectLocation = new AtomicReference<>();

        FilterState(String path, MockSession session) {
            this.path = path;
            this.session = session;
        }

        HttpServletRequest request() {
            return (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getContextPath" -> "/pfm";
                        case "getRequestURI" -> "/pfm" + path;
                        case "getSession" -> (session != null && !session.invalidated) ? session.proxy() : null;
                        case "setAttribute" -> {
                            requestAttributes.put((String) args[0], args[1]);
                            yield null;
                        }
                        case "getAttribute" -> requestAttributes.get((String) args[0]);
                        default -> null;
                    });
        }

        HttpServletResponse response() {
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "sendError" -> {
                            errorStatus.set((Integer) args[0]);
                            yield null;
                        }
                        case "sendRedirect" -> {
                            redirectLocation.set((String) args[0]);
                            yield null;
                        }
                        default -> null;
                    });
        }

        FilterChain chain() {
            return (req, resp) -> chainCalled.set(true);
        }
    }
}
