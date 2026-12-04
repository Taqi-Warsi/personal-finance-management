package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Budget;
import com.pfm.model.Role;
import com.pfm.service.BudgetService;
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
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;

/**
 * Thin MVC controller for authenticated {@link Role#USER} monthly budget management.
 */
@WebServlet(name = "BudgetServlet", urlPatterns = {"/user/budgets"})
public class BudgetServlet extends HttpServlet {

    private static final String BUDGETS_VIEW = "/WEB-INF/views/user/budgets.jsp";

    private final BudgetService budgetService;

    public BudgetServlet() {
        this(new BudgetService());
    }

    public BudgetServlet(BudgetService budgetService) {
        this.budgetService = Objects.requireNonNull(budgetService, "budgetService must not be null");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        AppUser actor = requireUserActor(req, resp);
        if (actor == null) {
            return;
        }

        String monthRaw = trimToEmpty(req.getParameter("month"));
        String editIdRaw = trimToEmpty(req.getParameter("editId"));
        req.setAttribute("filterMonth", monthRaw);

        String filterError = null;
        YearMonth filterMonth = null;
        if (!monthRaw.isEmpty()) {
            try {
                String validatedMonth = Budget.requireMonth(monthRaw);
                filterMonth = YearMonth.parse(validatedMonth);
            } catch (IllegalArgumentException | DateTimeParseException e) {
                filterError = e.getMessage();
            }
        }

        final List<Budget> budgets;
        try {
            budgets = (filterMonth != null)
                    ? budgetService.getBudgetsByMonth(actor, filterMonth)
                    : budgetService.getBudgetsByUser(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load budgets right now.");
            return;
        }

        if (!editIdRaw.isEmpty()) {
            Integer editId = parsePositiveInt(editIdRaw);
            if (editId == null) {
                if (filterError == null) {
                    filterError = "Budget ID must be a positive integer.";
                }
            } else {
                try {
                    Budget editBudget = budgetService.getBudgetById(actor, editId);
                    req.setAttribute("editBudget", editBudget);
                } catch (UnauthorizedAccessException e) {
                    resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
                    return;
                } catch (DataAccessException e) {
                    resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Unable to load budgets right now.");
                    return;
                }
            }
        }

        if (filterError != null) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            req.setAttribute("errorMessage", filterError);
        } else {
            attachFlashMessages(req);
        }

        req.setAttribute("budgets", budgets);
        attachCsrfToken(req);
        req.getRequestDispatcher(BUDGETS_VIEW).forward(req, resp);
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
            case "delete" -> handleDelete(req, resp, actor);
            default -> forwardFormError(
                    req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Unsupported budget action.", null);
        }
    }

    private void handleCreate(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String categoryRaw = trimToEmpty(req.getParameter("category"));
        String monthRaw = trimToEmpty(req.getParameter("month"));
        String limitRaw = trimToEmpty(req.getParameter("limitAmount"));

        req.setAttribute("formCategory", categoryRaw);
        req.setAttribute("formMonth", monthRaw);
        req.setAttribute("formLimitAmount", limitRaw);

        final String category;
        final String month;
        final BigDecimal limit;
        try {
            category = Budget.requireCategory(categoryRaw);
            month = Budget.requireMonth(monthRaw);
            limit = parseLimit(limitRaw);
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
            return;
        }

        try {
            budgetService.createBudget(actor, category, month, limit);
            resp.sendRedirect(req.getContextPath() + "/user/budgets?created=1");
        } catch (InvalidBudgetException | IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to create budget right now.");
        }
    }

    private void handleUpdate(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String idRaw = trimToEmpty(req.getParameter("budgetId"));
        String limitRaw = trimToEmpty(req.getParameter("limitAmount"));

        req.setAttribute("formLimitAmount", limitRaw);

        Integer budgetId = parsePositiveInt(idRaw);
        if (budgetId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Budget ID must be a positive integer.", null);
            return;
        }

        req.setAttribute("editBudgetId", budgetId);

        final BigDecimal newLimit;
        try {
            newLimit = parseLimit(limitRaw);
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), budgetId);
            return;
        }

        try {
            budgetService.updateBudgetLimit(actor, budgetId, newLimit);
            resp.sendRedirect(req.getContextPath() + "/user/budgets?updated=1");
        } catch (InvalidBudgetException | IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), budgetId);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update budget right now.");
        }
    }

    private void handleDelete(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        Integer budgetId = parsePositiveInt(trimToEmpty(req.getParameter("budgetId")));
        if (budgetId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Budget ID must be a positive integer.", null);
            return;
        }

        try {
            budgetService.deleteBudget(actor, budgetId);
            resp.sendRedirect(req.getContextPath() + "/user/budgets?deleted=1");
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to delete budget right now.");
        }
    }

    private static BigDecimal parseLimit(String limitRaw) {
        if (limitRaw.isEmpty()) {
            throw new IllegalArgumentException("Budget limit is required");
        }
        try {
            return Budget.requireLimit(new BigDecimal(limitRaw));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Budget limit must be a valid decimal number");
        }
    }

    private void forwardFormError(
            HttpServletRequest req,
            HttpServletResponse resp,
            AppUser actor,
            int statusCode,
            String errorMessage,
            Integer editBudgetId
    ) throws ServletException, IOException {
        final List<Budget> budgets;
        try {
            budgets = budgetService.getBudgetsByUser(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load budgets right now.");
            return;
        }
        req.setAttribute("budgets", budgets);
        if (editBudgetId != null) {
            req.setAttribute("editBudgetId", editBudgetId);
            for (Budget b : budgets) {
                if (b.getId() == editBudgetId) {
                    req.setAttribute("editBudget", b);
                    break;
                }
            }
        }
        resp.setStatus(statusCode);
        req.setAttribute("errorMessage", errorMessage);
        attachCsrfToken(req);
        req.getRequestDispatcher(BUDGETS_VIEW).forward(req, resp);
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
            req.setAttribute("successMessage", "Budget created successfully.");
        } else if ("1".equals(req.getParameter("updated"))) {
            req.setAttribute("successMessage", "Budget limit updated successfully.");
        } else if ("1".equals(req.getParameter("deleted"))) {
            req.setAttribute("successMessage", "Budget deleted successfully.");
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
