package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Feedback;
import com.pfm.model.Role;
import com.pfm.service.AuthenticationService;
import com.pfm.service.FeedbackService;
import com.pfm.web.filter.AuthenticationFilter;
import com.pfm.web.security.CsrfTokenManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Thin MVC controller for authenticated {@link Role#ADMIN} feedback triage and account provisioning.
 */
@WebServlet(name = "AdminServlet", urlPatterns = {"/admin/dashboard"})
public class AdminServlet extends HttpServlet {

    private static final String DASHBOARD_VIEW = "/WEB-INF/views/admin/dashboard.jsp";
    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    private final FeedbackService feedbackService;
    private final AuthenticationService authService;

    public AdminServlet() {
        this(new FeedbackService(), new AuthenticationService());
    }

    public AdminServlet(FeedbackService feedbackService, AuthenticationService authService) {
        this.feedbackService = Objects.requireNonNull(feedbackService, "feedbackService must not be null");
        this.authService = Objects.requireNonNull(authService, "authService must not be null");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        AppUser actor = requireAdminActor(req, resp);
        if (actor == null) {
            return;
        }

        String statusRaw = trimToEmpty(req.getParameter("status"));
        req.setAttribute("filterStatus", statusRaw);

        String filterError = null;
        String validStatus = null;
        if (!statusRaw.isEmpty()) {
            try {
                validStatus = Feedback.requireValidStatus(statusRaw);
                req.setAttribute("filterStatus", validStatus);
            } catch (IllegalArgumentException e) {
                filterError = e.getMessage();
            }
        }

        final List<Feedback> feedbackList;
        try {
            feedbackList = (validStatus != null)
                    ? feedbackService.getFeedbackByStatus(actor, validStatus)
                    : feedbackService.getAllFeedback(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load admin dashboard right now.");
            return;
        } catch (RuntimeException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load admin dashboard right now.");
            return;
        }

        if (filterError != null) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            req.setAttribute("errorMessage", filterError);
        } else {
            attachFlashMessages(req);
        }

        req.setAttribute("feedbackList", feedbackList);
        attachCsrfToken(req);
        req.getRequestDispatcher(DASHBOARD_VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!CsrfTokenManager.isValid(req)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token");
            return;
        }

        AppUser actor = requireAdminActor(req, resp);
        if (actor == null) {
            return;
        }

        String action = trimToEmpty(req.getParameter("action"));
        switch (action) {
            case "updateFeedbackStatus" -> handleUpdateFeedbackStatus(req, resp, actor);
            case "createAccount" -> handleCreateAccount(req, resp, actor);
            default -> forwardFormError(
                    req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Unsupported admin action.");
        }
    }

    private void handleUpdateFeedbackStatus(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        Integer feedbackId = parsePositiveInt(trimToEmpty(req.getParameter("feedbackId")));
        if (feedbackId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Feedback ID must be a positive integer.");
            return;
        }

        final String validatedStatus;
        try {
            validatedStatus = Feedback.requireValidStatus(trimToEmpty(req.getParameter("status")));
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
            return;
        }

        try {
            feedbackService.updateFeedbackStatus(actor, feedbackId, validatedStatus);
            resp.sendRedirect(req.getContextPath() + "/admin/dashboard?statusUpdated=1");
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update feedback status right now.");
        } catch (RuntimeException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update feedback status right now.");
        }
    }

    private void handleCreateAccount(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String nameRaw = trimToEmpty(req.getParameter("name"));
        String emailRaw = trimToEmpty(req.getParameter("email"));
        String passwordRaw = req.getParameter("password");
        String roleRaw = trimToEmpty(req.getParameter("role")).toUpperCase(Locale.ROOT);

        req.setAttribute("formName", nameRaw);
        req.setAttribute("formEmail", emailRaw);
        req.setAttribute("formRole", roleRaw);

        final Role targetRole;
        if ("USER".equals(roleRaw)) {
            targetRole = Role.USER;
        } else if ("ADVISOR".equals(roleRaw)) {
            targetRole = Role.ADVISOR;
        } else {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Role must be USER or ADVISOR.");
            return;
        }

        try {
            authService.createAccount(actor, nameRaw, emailRaw, passwordRaw, targetRole);
            resp.sendRedirect(req.getContextPath() + "/admin/dashboard?accountCreated=1");
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            if (isDuplicateKey(e)) {
                forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                        "An account with that email already exists.");
            } else {
                resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Unable to create account right now.");
            }
        } catch (RuntimeException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to create account right now.");
        }
    }

    private void forwardFormError(
            HttpServletRequest req,
            HttpServletResponse resp,
            AppUser actor,
            int statusCode,
            String errorMessage
    ) throws ServletException, IOException {
        final List<Feedback> feedbackList;
        try {
            feedbackList = feedbackService.getAllFeedback(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load admin dashboard right now.");
            return;
        } catch (RuntimeException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load admin dashboard right now.");
            return;
        }
        req.setAttribute("feedbackList", feedbackList);
        resp.setStatus(statusCode);
        req.setAttribute("errorMessage", errorMessage);
        attachCsrfToken(req);
        req.getRequestDispatcher(DASHBOARD_VIEW).forward(req, resp);
    }

    private static AppUser requireAdminActor(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Object rawActor = req.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
        if (!(rawActor instanceof AppUser actor) || actor.getRole() != Role.ADMIN) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return null;
        }
        return actor;
    }

    private static void attachCsrfToken(HttpServletRequest req) {
        HttpSession session = req.getSession(true);
        req.setAttribute(CsrfTokenManager.REQUEST_TOKEN_ATTR, CsrfTokenManager.getOrCreateToken(session));
    }

    private static void attachFlashMessages(HttpServletRequest req) {
        if ("1".equals(req.getParameter("statusUpdated"))) {
            req.setAttribute("successMessage", "Feedback status updated successfully.");
        } else if ("1".equals(req.getParameter("accountCreated"))) {
            req.setAttribute("successMessage", "Account created successfully.");
        }
    }

    private static boolean isDuplicateKey(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getErrorCode() == MYSQL_DUPLICATE_ENTRY) {
                return true;
            }
        }
        return false;
    }

    private static Integer parsePositiveInt(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(raw);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
