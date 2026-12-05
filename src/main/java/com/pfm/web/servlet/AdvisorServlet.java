package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Advice;
import com.pfm.model.AppUser;
import com.pfm.model.Interaction;
import com.pfm.model.Role;
import com.pfm.service.AdviceService;
import com.pfm.service.InteractionService;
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
 * Thin MVC controller for authenticated {@link Role#ADVISOR} advice management and user interactions.
 */
@WebServlet(name = "AdvisorServlet", urlPatterns = {"/advisor/advice"})
public class AdvisorServlet extends HttpServlet {

    private static final String ADVICE_VIEW = "/WEB-INF/views/advisor/advice.jsp";

    private final AdviceService adviceService;
    private final InteractionService interactionService;

    public AdvisorServlet() {
        this(new AdviceService(), new InteractionService());
    }

    public AdvisorServlet(AdviceService adviceService, InteractionService interactionService) {
        this.adviceService = Objects.requireNonNull(adviceService, "adviceService must not be null");
        this.interactionService = Objects.requireNonNull(interactionService, "interactionService must not be null");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        AppUser actor = requireAdvisorActor(req, resp);
        if (actor == null) {
            return;
        }

        final List<Advice> adviceList;
        final List<Interaction> interactions;
        try {
            adviceList = adviceService.getAdviceByAdvisor(actor);
            interactions = interactionService.getAdvisorInteractions(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load advisor console right now.");
            return;
        }

        String viewError = null;
        String userIdRaw = trimToEmpty(req.getParameter("userId"));
        req.setAttribute("filterUserId", userIdRaw);
        if (!userIdRaw.isEmpty()) {
            Integer userId = parsePositiveInt(userIdRaw);
            if (userId == null) {
                viewError = "Target user ID must be a positive integer.";
            } else {
                try {
                    List<Interaction> conversation = interactionService.getConversation(actor, userId);
                    req.setAttribute("conversation", conversation);
                    req.setAttribute("selectedUserId", userId);
                } catch (IllegalArgumentException e) {
                    viewError = e.getMessage();
                } catch (UnauthorizedAccessException e) {
                    resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
                    return;
                } catch (DataAccessException e) {
                    resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Unable to load conversation right now.");
                    return;
                }
            }
        }

        String editIdRaw = trimToEmpty(req.getParameter("editId"));
        if (!editIdRaw.isEmpty()) {
            Integer editId = parsePositiveInt(editIdRaw);
            if (editId == null) {
                if (viewError == null) {
                    viewError = "Advice ID must be a positive integer.";
                }
            } else {
                Advice matched = findOwnedAdvice(adviceList, editId);
                if (matched == null) {
                    resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
                    return;
                }
                req.setAttribute("editAdvice", matched);
            }
        }

        if (viewError != null) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            req.setAttribute("errorMessage", viewError);
        } else {
            attachFlashMessages(req);
        }

        req.setAttribute("adviceList", adviceList);
        req.setAttribute("interactions", interactions);
        attachCsrfToken(req);
        req.getRequestDispatcher(ADVICE_VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!CsrfTokenManager.isValid(req)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token");
            return;
        }

        AppUser actor = requireAdvisorActor(req, resp);
        if (actor == null) {
            return;
        }

        String action = trimToEmpty(req.getParameter("action"));
        switch (action) {
            case "createAdvice" -> handleCreateAdvice(req, resp, actor);
            case "updateAdvice" -> handleUpdateAdvice(req, resp, actor);
            case "deleteAdvice" -> handleDeleteAdvice(req, resp, actor);
            case "sendInteraction" -> handleSendInteraction(req, resp, actor);
            default -> forwardFormError(
                    req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Unsupported advisor action.", null);
        }
    }

    private void handleCreateAdvice(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String userIdRaw = trimToEmpty(req.getParameter("targetUserId"));
        String messageRaw = req.getParameter("message");

        req.setAttribute("formTargetUserId", userIdRaw);
        req.setAttribute("formAdviceMessage", messageRaw == null ? "" : messageRaw.trim());

        Integer targetUserId = parsePositiveInt(userIdRaw);
        if (targetUserId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Target user ID must be a positive integer.", null);
            return;
        }

        try {
            adviceService.createAdvice(actor, targetUserId, messageRaw);
            resp.sendRedirect(req.getContextPath() + "/advisor/advice?adviceCreated=1");
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to save advice right now.");
        }
    }

    private void handleUpdateAdvice(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String idRaw = trimToEmpty(req.getParameter("adviceId"));
        String messageRaw = req.getParameter("message");

        req.setAttribute("formAdviceMessage", messageRaw == null ? "" : messageRaw.trim());

        Integer adviceId = parsePositiveInt(idRaw);
        if (adviceId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Advice ID must be a positive integer.", null);
            return;
        }

        req.setAttribute("editAdviceId", adviceId);

        try {
            adviceService.updateAdvice(actor, adviceId, messageRaw);
            resp.sendRedirect(req.getContextPath() + "/advisor/advice?adviceUpdated=1");
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), adviceId);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update advice right now.");
        }
    }

    private void handleDeleteAdvice(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        Integer adviceId = parsePositiveInt(trimToEmpty(req.getParameter("adviceId")));
        if (adviceId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Advice ID must be a positive integer.", null);
            return;
        }

        try {
            adviceService.deleteAdvice(actor, adviceId);
            resp.sendRedirect(req.getContextPath() + "/advisor/advice?adviceDeleted=1");
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to delete advice right now.");
        }
    }

    private void handleSendInteraction(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String userIdRaw = trimToEmpty(req.getParameter("targetUserId"));
        String messageRaw = req.getParameter("message");

        req.setAttribute("formInteractionUserId", userIdRaw);
        req.setAttribute("formInteractionMessage", messageRaw == null ? "" : messageRaw.trim());

        Integer targetUserId = parsePositiveInt(userIdRaw);
        if (targetUserId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Target user ID must be a positive integer.", null);
            return;
        }

        try {
            interactionService.sendMessage(actor, targetUserId, messageRaw);
            resp.sendRedirect(req.getContextPath()
                    + "/advisor/advice?messageSent=1&userId=" + targetUserId);
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to send message right now.");
        }
    }

    private void forwardFormError(
            HttpServletRequest req,
            HttpServletResponse resp,
            AppUser actor,
            int statusCode,
            String errorMessage,
            Integer editAdviceId
    ) throws ServletException, IOException {
        final List<Advice> adviceList;
        final List<Interaction> interactions;
        try {
            adviceList = adviceService.getAdviceByAdvisor(actor);
            interactions = interactionService.getAdvisorInteractions(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load advisor console right now.");
            return;
        }
        req.setAttribute("adviceList", adviceList);
        req.setAttribute("interactions", interactions);
        if (editAdviceId != null) {
            req.setAttribute("editAdviceId", editAdviceId);
            Advice matched = findOwnedAdvice(adviceList, editAdviceId);
            if (matched != null) {
                req.setAttribute("editAdvice", matched);
            }
        }
        resp.setStatus(statusCode);
        req.setAttribute("errorMessage", errorMessage);
        attachCsrfToken(req);
        req.getRequestDispatcher(ADVICE_VIEW).forward(req, resp);
    }

    private static Advice findOwnedAdvice(List<Advice> adviceList, int adviceId) {
        if (adviceList == null) {
            return null;
        }
        for (Advice a : adviceList) {
            if (a != null && a.getId() == adviceId) {
                return a;
            }
        }
        return null;
    }

    private static AppUser requireAdvisorActor(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Object rawActor = req.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
        if (!(rawActor instanceof AppUser actor) || actor.getRole() != Role.ADVISOR) {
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
        if ("1".equals(req.getParameter("adviceCreated"))) {
            req.setAttribute("successMessage", "Advice created successfully.");
        } else if ("1".equals(req.getParameter("adviceUpdated"))) {
            req.setAttribute("successMessage", "Advice updated successfully.");
        } else if ("1".equals(req.getParameter("adviceDeleted"))) {
            req.setAttribute("successMessage", "Advice deleted successfully.");
        } else if ("1".equals(req.getParameter("messageSent"))) {
            req.setAttribute("successMessage", "Message sent successfully.");
        }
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
