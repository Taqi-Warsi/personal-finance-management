package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.InvalidBudgetException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Budget;
import com.pfm.model.Expense;
import com.pfm.model.Role;
import com.pfm.service.ExpenseService;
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
import java.util.List;
import java.util.Objects;

/**
 * Thin MVC controller for authenticated {@link Role#USER} expense CRUD and date-range filtering.
 */
@WebServlet(name = "ExpenseServlet", urlPatterns = {"/user/expenses"})
public class ExpenseServlet extends HttpServlet {

    private static final String EXPENSES_VIEW = "/WEB-INF/views/user/expenses.jsp";

    private final ExpenseService expenseService;

    public ExpenseServlet() {
        this(new ExpenseService());
    }

    public ExpenseServlet(ExpenseService expenseService) {
        this.expenseService = Objects.requireNonNull(expenseService, "expenseService must not be null");
    }

    @Override
    public void init() throws ServletException {
        super.init();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        AppUser actor = requireUserActor(req, resp);
        if (actor == null) {
            return;
        }

        String startRaw = trimToEmpty(req.getParameter("startDate"));
        String endRaw = trimToEmpty(req.getParameter("endDate"));
        String editIdRaw = trimToEmpty(req.getParameter("editId"));

        req.setAttribute("filterStartDate", startRaw);
        req.setAttribute("filterEndDate", endRaw);

        String filterError = null;
        LocalDate startDate = null;
        LocalDate endDate = null;
        if (!startRaw.isEmpty() || !endRaw.isEmpty()) {
            if (startRaw.isEmpty() || endRaw.isEmpty()) {
                filterError = "Both start date and end date are required for date filtering.";
            } else {
                try {
                    startDate = LocalDate.parse(startRaw);
                    endDate = LocalDate.parse(endRaw);
                    if (startDate.isAfter(endDate)) {
                        filterError = "Start date cannot be after end date.";
                        startDate = null;
                        endDate = null;
                    }
                } catch (DateTimeParseException e) {
                    filterError = "Filter dates must use yyyy-MM-dd format.";
                    startDate = null;
                    endDate = null;
                }
            }
        }

        final List<Expense> expenses;
        try {
            expenses = (startDate != null && endDate != null)
                    ? expenseService.getExpensesByDateRange(actor, startDate, endDate)
                    : expenseService.getExpensesByUser(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load expenses right now.");
            return;
        }

        if (!editIdRaw.isEmpty()) {
            Integer editId = parsePositiveInt(editIdRaw);
            if (editId == null) {
                if (filterError == null) {
                    filterError = "Expense ID must be a positive integer.";
                }
            } else {
                try {
                    Expense editExpense = expenseService.getExpenseById(actor, editId);
                    req.setAttribute("editExpense", editExpense);
                } catch (UnauthorizedAccessException e) {
                    resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
                    return;
                } catch (DataAccessException e) {
                    resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Unable to load expenses right now.");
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

        req.setAttribute("expenses", expenses);
        attachCsrfToken(req);
        req.getRequestDispatcher(EXPENSES_VIEW).forward(req, resp);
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
            case "add" -> handleAdd(req, resp, actor);
            case "update" -> handleUpdate(req, resp, actor);
            case "delete" -> handleDelete(req, resp, actor);
            default -> forwardFormError(
                    req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Unsupported expense action.", null);
        }
    }

    private void handleAdd(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String categoryRaw = trimToEmpty(req.getParameter("category"));
        String amountRaw = trimToEmpty(req.getParameter("amount"));
        String dateRaw = trimToEmpty(req.getParameter("expenseDate"));
        String noteRaw = req.getParameter("note");

        preserveFormFields(req, categoryRaw, amountRaw, dateRaw, noteRaw);

        Expense candidate;
        try {
            candidate = buildValidatedExpense(0, actor.getId(), categoryRaw, amountRaw, dateRaw, noteRaw);
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
            return;
        }

        try {
            Budget updatedBudget = expenseService.addExpense(actor, candidate);
            String target = req.getContextPath() + "/user/expenses?added=1";
            if (updatedBudget != null && updatedBudget.isExceeded()) {
                target += "&overspent=1";
            }
            resp.sendRedirect(target);
        } catch (InvalidBudgetException | IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to save expense right now.");
        }
    }

    private void handleUpdate(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        String idRaw = trimToEmpty(req.getParameter("expenseId"));
        String categoryRaw = trimToEmpty(req.getParameter("category"));
        String amountRaw = trimToEmpty(req.getParameter("amount"));
        String dateRaw = trimToEmpty(req.getParameter("expenseDate"));
        String noteRaw = req.getParameter("note");

        preserveFormFields(req, categoryRaw, amountRaw, dateRaw, noteRaw);

        Integer expenseId = parsePositiveInt(idRaw);
        if (expenseId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Expense ID must be a positive integer.", null);
            return;
        }

        req.setAttribute("editExpenseId", expenseId);

        Expense updated;
        try {
            updated = buildValidatedExpense(expenseId, actor.getId(), categoryRaw, amountRaw, dateRaw, noteRaw);
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), expenseId);
            return;
        }

        try {
            expenseService.updateExpense(actor, expenseId, updated);
            resp.sendRedirect(req.getContextPath() + "/user/expenses?updated=1");
        } catch (InvalidBudgetException | IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), expenseId);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update expense right now.");
        }
    }

    private void handleDelete(HttpServletRequest req, HttpServletResponse resp, AppUser actor)
            throws ServletException, IOException {
        Integer expenseId = parsePositiveInt(trimToEmpty(req.getParameter("expenseId")));
        if (expenseId == null) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST,
                    "Expense ID must be a positive integer.", null);
            return;
        }

        try {
            expenseService.deleteExpense(actor, expenseId);
            resp.sendRedirect(req.getContextPath() + "/user/expenses?deleted=1");
        } catch (IllegalArgumentException e) {
            forwardFormError(req, resp, actor, HttpServletResponse.SC_BAD_REQUEST, e.getMessage(), null);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to delete expense right now.");
        }
    }

    private static Expense buildValidatedExpense(
            int expenseId,
            int actorUserId,
            String categoryRaw,
            String amountRaw,
            String dateRaw,
            String noteRaw
    ) {
        String category = Expense.requireCategory(categoryRaw);
        if (amountRaw.isEmpty()) {
            throw new IllegalArgumentException("Expense amount is required");
        }
        final BigDecimal amount;
        try {
            amount = Expense.requireAmount(new BigDecimal(amountRaw));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expense amount must be a valid decimal number");
        }
        if (dateRaw.isEmpty()) {
            throw new IllegalArgumentException("Expense date is required");
        }
        final LocalDate expenseDate;
        try {
            expenseDate = Expense.requireExpenseDate(LocalDate.parse(dateRaw));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Expense date must use yyyy-MM-dd format");
        }
        String note = Expense.normalizeNote(noteRaw);
        return new Expense(expenseId, actorUserId, category, amount, expenseDate, note);
    }

    private void forwardFormError(
            HttpServletRequest req,
            HttpServletResponse resp,
            AppUser actor,
            int statusCode,
            String errorMessage,
            Integer editExpenseId
    ) throws ServletException, IOException {
        try {
            req.setAttribute("expenses", expenseService.getExpensesByUser(actor));
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load expenses right now.");
            return;
        }
        resp.setStatus(statusCode);
        req.setAttribute("errorMessage", errorMessage);
        if (editExpenseId != null) {
            req.setAttribute("editExpenseId", editExpenseId);
        }
        attachCsrfToken(req);
        req.getRequestDispatcher(EXPENSES_VIEW).forward(req, resp);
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
        if ("1".equals(req.getParameter("added"))) {
            req.setAttribute("successMessage", "Expense added successfully.");
        } else if ("1".equals(req.getParameter("updated"))) {
            req.setAttribute("successMessage", "Expense updated successfully.");
        } else if ("1".equals(req.getParameter("deleted"))) {
            req.setAttribute("successMessage", "Expense deleted successfully.");
        }
        if ("1".equals(req.getParameter("overspent"))) {
            req.setAttribute("warningMessage",
                    "Budget alert: this expense pushed your category budget over its limit.");
        }
    }

    private static void preserveFormFields(
            HttpServletRequest req,
            String category,
            String amount,
            String expenseDate,
            String note
    ) {
        req.setAttribute("formCategory", category);
        req.setAttribute("formAmount", amount);
        req.setAttribute("formExpenseDate", expenseDate);
        req.setAttribute("formNote", note == null ? "" : note.trim());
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

    @Override
    public void destroy() {
        super.destroy();
    }
}
