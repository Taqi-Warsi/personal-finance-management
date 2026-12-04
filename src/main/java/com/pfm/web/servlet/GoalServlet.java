package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Goal;
import com.pfm.model.GoalStatus;
import com.pfm.model.Role;
import com.pfm.service.GoalService;
import com.pfm.web.filter.AuthenticationFilter;
import com.pfm.web.security.CsrfTokenManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Thin MVC controller for authenticated {@link Role#USER} financial goals and savings tracking.
 */
@WebServlet(name = "GoalServlet", urlPatterns = {"/user/goals"})
public class GoalServlet extends HttpServlet {

    private static final String GOALS_VIEW = "/WEB-INF/views/user/goals.jsp";

    private final GoalService goalService;

    public GoalServlet() {
        this(new GoalService());
    }

    public GoalServlet(GoalService goalService) {
        this.goalService = Objects.requireNonNull(goalService, "goalService must not be null");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        AppUser actor = requireUserActor(req, resp);
        if (actor == null) {
            return;
        }

        final List<Goal> goals;
        try {
            goals = goalService.getGoalsByUser(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load goals right now.");
            return;
        }

        String editIdRaw = trimToEmpty(req.getParameter("editId"));
        String viewError = null;
        if (!editIdRaw.isEmpty()) {
            Integer editId = parsePositiveInt(editIdRaw);
            if (editId == null) {
                viewError = "Goal ID must be a positive integer.";
            } else {
                try {
                    Goal editGoal = goalService.getGoalById(actor, editId);
                    req.setAttribute("editGoal", editGoal);
                } catch (UnauthorizedAccessException e) {
                    resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
                    return;
                } catch (DataAccessException e) {
                    resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Unable to load goals right now.");
                    return;
                }
            }
        }

        if (viewError != null) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            req.setAttribute("errorMessage", viewError);
        } else {
            attachFlashMessages(req);
        }

        attachGoalMetrics(req, goals);
        attachCsrfToken(req);
        req.getRequestDispatcher(GOALS_VIEW).forward(req, resp);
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

        String action = trimToEmpty(req.getParameter("action"));
        switch (action) {
            case "create" -> handleCreate(req, resp, actor);
            case "update" -> handleUpdate(req, resp, actor);
            case "contribute" -> handleContribute(req, resp, actor);
            default -> forwardFormError(
                    req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Unsupported goal action.", null);
        }
    }

    private void handleCreate(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String nameRaw = trimToEmpty(req.getParameter("goalName"));
        String descRaw = req.getParameter("description");
        String targetRaw = trimToEmpty(req.getParameter("targetAmount"));
        String deadlineRaw = trimToEmpty(req.getParameter("deadline"));

        preserveFormFields(req, nameRaw, descRaw, targetRaw, deadlineRaw);

        final String goalName;
        final String description;
        final BigDecimal targetAmount;
        final LocalDate deadline;
        try {
            goalName = Goal.requireGoalName(nameRaw);
            description = Goal.normalizeDescription(descRaw);
            targetAmount = parsePositiveAmount(targetRaw, "Target amount");
            deadline = parseOptionalDate(deadlineRaw);
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
            return;
        }

        try {
            goalService.createGoal(actor, goalName, description, targetAmount, deadline);
            resp.sendRedirect(req.getContextPath() + "/user/goals?created=1");
        } catch (IllegalArgumentException | IllegalStateException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to create goal right now.");
        }
    }

    private void handleUpdate(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String idRaw = trimToEmpty(req.getParameter("goalId"));
        String nameRaw = trimToEmpty(req.getParameter("goalName"));
        String descRaw = req.getParameter("description");
        String targetRaw = trimToEmpty(req.getParameter("targetAmount"));
        String deadlineRaw = trimToEmpty(req.getParameter("deadline"));

        preserveFormFields(req, nameRaw, descRaw, targetRaw, deadlineRaw);

        Integer goalId = parsePositiveInt(idRaw);
        if (goalId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Goal ID must be a positive integer.", null);
            return;
        }

        req.setAttribute("editGoalId", goalId);

        final String goalName;
        final String description;
        final BigDecimal targetAmount;
        final LocalDate deadline;
        try {
            goalName = Goal.requireGoalName(nameRaw);
            description = Goal.normalizeDescription(descRaw);
            targetAmount = parsePositiveAmount(targetRaw, "Target amount");
            deadline = parseOptionalDate(deadlineRaw);
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), goalId);
            return;
        }

        try {
            goalService.updateGoal(actor, goalId, goalName, description, targetAmount, deadline);
            resp.sendRedirect(req.getContextPath() + "/user/goals?updated=1");
        } catch (IllegalArgumentException | IllegalStateException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), goalId);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update goal right now.");
        }
    }

    private void handleContribute(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        Integer goalId = parsePositiveInt(trimToEmpty(req.getParameter("goalId")));
        if (goalId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Goal ID must be a positive integer.", null);
            return;
        }

        String contributionRaw = trimToEmpty(req.getParameter("contribution"));
        final BigDecimal contribution;
        try {
            contribution = parsePositiveAmount(contributionRaw, "Savings contribution");
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
            return;
        }

        try {
            Goal updated = goalService.addSavings(actor, goalId, contribution);
            String target = req.getContextPath() + "/user/goals?contributed=1";
            if (updated != null && updated.getStatus() == GoalStatus.COMPLETED) {
                target += "&completed=1";
            }
            resp.sendRedirect(target);
        } catch (IllegalArgumentException | IllegalStateException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to record savings contribution right now.");
        }
    }

    private void attachGoalMetrics(HttpServletRequest req, List<Goal> goals) {
        Map<Integer, BigDecimal> remainingAmounts = new HashMap<>();
        Map<Integer, BigDecimal> progressPercents = new HashMap<>();
        if (goals != null) {
            for (Goal g : goals) {
                if (g != null) {
                    remainingAmounts.put(g.getId(), goalService.calculateRemainingAmount(g));
                    progressPercents.put(g.getId(), goalService.calculateProgress(g));
                }
            }
        }
        req.setAttribute("goals", goals);
        req.setAttribute("remainingAmounts", remainingAmounts);
        req.setAttribute("progressPercents", progressPercents);
    }

    private void forwardFormError(
            HttpServletRequest req,
            HttpServletResponse resp,
            AppUser actor,
            int statusCode,
            String errorMessage,
            Integer editGoalId
    ) throws ServletException, IOException {
        final List<Goal> goals;
        try {
            goals = goalService.getGoalsByUser(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load goals right now.");
            return;
        }
        attachGoalMetrics(req, goals);
        if (editGoalId != null) {
            req.setAttribute("editGoalId", editGoalId);
            for (Goal g : goals) {
                if (g.getId() == editGoalId) {
                    req.setAttribute("editGoal", g);
                    break;
                }
            }
        }
        resp.setStatus(statusCode);
        req.setAttribute("errorMessage", errorMessage);
        attachCsrfToken(req);
        req.getRequestDispatcher(GOALS_VIEW).forward(req, resp);
    }

    private static BigDecimal parsePositiveAmount(String raw, String fieldName) {
        if (raw.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        try {
            return Goal.requirePositiveMonetaryAmount(new BigDecimal(raw), fieldName);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " must be a valid decimal number");
        }
    }

    private static LocalDate parseOptionalDate(String raw) {
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Deadline must use yyyy-MM-dd format");
        }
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
        if ("1".equals(req.getParameter("created"))) {
            req.setAttribute("successMessage", "Goal created successfully.");
        } else if ("1".equals(req.getParameter("updated"))) {
            req.setAttribute("successMessage", "Goal updated successfully.");
        } else if ("1".equals(req.getParameter("contributed"))) {
            req.setAttribute("successMessage", "Savings contribution recorded.");
        }
        if ("1".equals(req.getParameter("completed"))) {
            req.setAttribute("warningMessage", "Congratulations! You have reached your goal target.");
        }
    }

    private static void preserveFormFields(
            HttpServletRequest req,
            String goalName,
            String description,
            String targetAmount,
            String deadline
    ) {
        req.setAttribute("formGoalName", goalName);
        req.setAttribute("formDescription", description == null ? "" : description.trim());
        req.setAttribute("formTargetAmount", targetAmount);
        req.setAttribute("formDeadline", deadline);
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
