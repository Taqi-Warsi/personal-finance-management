package com.pfm.web.filter;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Role;
import com.pfm.service.AccessControl;
import com.pfm.web.security.SessionActorResolver;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Objects;
import java.util.Set;

/**
 * Centralized authentication and role-based authorization filter for all incoming HTTP requests.
 */
@WebFilter(filterName = "AuthenticationFilter", urlPatterns = {"/*"})
public class AuthenticationFilter implements Filter {

    public static final String REQUEST_ACTOR_ATTR = "authenticatedUser";

    private static final Set<String> PUBLIC_ROUTES = Set.of(
            "/",
            "/health",
            "/login",
            "/register",
            "/logout"
    );

    private final SessionActorResolver sessionActorResolver;

    public AuthenticationFilter() {
        this(new SessionActorResolver());
    }

    public AuthenticationFilter(SessionActorResolver sessionActorResolver) {
        this.sessionActorResolver = Objects.requireNonNull(
                sessionActorResolver, "sessionActorResolver must not be null");
    }

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // No filter-config state required
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!(request instanceof HttpServletRequest httpReq)
                || !(response instanceof HttpServletResponse httpResp)) {
            throw new ServletException("Only HTTP requests are supported");
        }

        String path = resolveRoute(httpReq);
        if (PUBLIC_ROUTES.contains(path)) {
            chain.doFilter(request, response);
            return;
        }

        Role requiredRole = requiredRoleFor(path);
        if (requiredRole == null) {
            httpResp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        }

        final AppUser actor;
        try {
            actor = sessionActorResolver.resolveAuthenticatedUser(httpReq);
        } catch (DataAccessException e) {
            httpResp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to verify session right now.");
            return;
        }

        if (actor == null) {
            String contextPath = httpReq.getContextPath();
            String loginTarget = (contextPath == null ? "" : contextPath) + "/login";
            httpResp.sendRedirect(loginTarget);
            return;
        }

        try {
            AccessControl.requireActor(actor, requiredRole, null);
        } catch (UnauthorizedAccessException | IllegalArgumentException e) {
            httpResp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        }

        httpReq.setAttribute(REQUEST_ACTOR_ATTR, actor);
        chain.doFilter(request, response);
    }

    static String resolveRoute(HttpServletRequest req) {
        String uri = req.getRequestURI();
        if (uri == null) {
            return "/";
        }
        String contextPath = req.getContextPath();
        String path = uri;
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            path = uri.substring(contextPath.length());
        }
        int paramIdx = path.indexOf(';');
        if (paramIdx >= 0) {
            path = path.substring(0, paramIdx);
        }
        if (path.isEmpty()) {
            return "/";
        }
        return path;
    }

    static Role requiredRoleFor(String path) {
        if ("/user".equals(path) || path.startsWith("/user/")) {
            return Role.USER;
        }
        if ("/advisor".equals(path) || path.startsWith("/advisor/")) {
            return Role.ADVISOR;
        }
        if ("/admin".equals(path) || path.startsWith("/admin/")) {
            return Role.ADMIN;
        }
        return null;
    }

    @Override
    public void destroy() {
        // No resources to release
    }
}
