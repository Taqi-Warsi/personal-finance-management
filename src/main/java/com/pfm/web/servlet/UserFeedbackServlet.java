package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Feedback;
import com.pfm.model.Role;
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
import java.util.List;
import java.util.Objects;

/**
 * Thin MVC controller for authenticated {@link Role#USER} feedback submission and history.
 */
@WebServlet(name = "UserFeedbackServlet", urlPatterns = {"/user/feedback"})
public class UserFeedbackServlet extends HttpServlet {

    private static final String FEEDBACK_VIEW = "/WEB-INF/views/user/feedback.jsp";

    private final FeedbackService feedbackService;

    public UserFeedbackServlet() {
        this(new FeedbackService());
    }

    public UserFeedbackServlet(FeedbackService feedbackService) {
        this.feedbackService = Objects.requireNonNull(feedbackService, "feedbackService must not be null");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        AppUser actor = requireUserActor(req, resp);
        if (actor == null) {
            return;
        }

        final List<Feedback> feedbackList;
        try {
            feedbackList = feedbackService.getUserFeedback(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load feedback right now.");
            return;
        } catch (RuntimeException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load feedback right now.");
            return;
        }

        attachFlashMessages(req);
        req.setAttribute("feedbackList", feedbackList);
        attachCsrfToken(req);
        req.getRequestDispatcher(FEEDBACK_VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!CsrfTokenManager.isValid(req)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token");
            return;
        }

        AppUser actor = requireUserActor(req, resp);
        if (actor == null) {
            return;
        }

        String messageRaw = req.getParameter("message");
        req.setAttribute("formMessage", messageRaw == null ? "" : messageRaw.trim());

        try {
            feedbackService.submitFeedback(actor, messageRaw);
            resp.sendRedirect(req.getContextPath() + "/user/feedback?submitted=1");
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to submit feedback right now.");
        } catch (RuntimeException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to submit feedback right now.");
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
            feedbackList = feedbackService.getUserFeedback(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load feedback right now.");
            return;
        } catch (RuntimeException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load feedback right now.");
            return;
        }
        req.setAttribute("feedbackList", feedbackList);
        resp.setStatus(statusCode);
        req.setAttribute("errorMessage", errorMessage);
        attachCsrfToken(req);
        req.getRequestDispatcher(FEEDBACK_VIEW).forward(req, resp);
    }

    private static AppUser requireUserActor(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Object rawActor = req.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
        if (!(rawActor instanceof AppUser actor) || actor.getRole() != Role.USER) {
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
        if ("1".equals(req.getParameter("submitted"))) {
            req.setAttribute("successMessage", "Feedback submitted successfully.");
        }
    }
}
