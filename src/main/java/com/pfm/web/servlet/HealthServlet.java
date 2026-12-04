package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.model.AppUser;
import com.pfm.web.security.CsrfTokenManager;
import com.pfm.web.security.SessionActorResolver;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Objects;

/**
 * Minimal landing and health-check controller for WAR deployment and Stage 2 session status display.
 */
@WebServlet(name = "HealthServlet", urlPatterns = {"/health", ""})
public class HealthServlet extends HttpServlet {

    private static final String HOME_VIEW = "/WEB-INF/views/home.jsp";

    private final SessionActorResolver sessionActorResolver;

    public HealthServlet() {
        this(new SessionActorResolver());
    }

    public HealthServlet(SessionActorResolver sessionActorResolver) {
        this.sessionActorResolver = Objects.requireNonNull(
                sessionActorResolver, "sessionActorResolver must not be null");
    }

    @Override
    public void init() throws ServletException {
        super.init();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String servletPath = req.getServletPath();
        if ("/health".equals(servletPath)) {
            resp.setStatus(HttpServletResponse.SC_OK);
            resp.setContentType("text/plain; charset=UTF-8");
            resp.setCharacterEncoding("UTF-8");
            PrintWriter writer = resp.getWriter();
            writer.write("OK");
            return;
        }

        final AppUser currentUser;
        try {
            currentUser = sessionActorResolver.resolveAuthenticatedUser(req);
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to verify session right now.");
            return;
        }

        if (currentUser != null) {
            HttpSession session = req.getSession(false);
            if (session != null) {
                req.setAttribute(CsrfTokenManager.REQUEST_TOKEN_ATTR,
                        CsrfTokenManager.getOrCreateToken(session));
            }
            req.setAttribute("currentUserName", currentUser.getName());
            req.setAttribute("currentUserRole", currentUser.getRole().name());
        }
        req.getRequestDispatcher(HOME_VIEW).forward(req, resp);
    }

    @Override
    public void destroy() {
        super.destroy();
    }
}
