package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.FinancialReport;
import com.pfm.model.Role;
import com.pfm.service.ReportService;
import com.pfm.web.filter.AuthenticationFilter;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Read-only MVC controller for authenticated {@link Role#USER} financial reports.
 */
@WebServlet(name = "ReportServlet", urlPatterns = {"/user/reports"})
public class ReportServlet extends HttpServlet {

    private static final String REPORTS_VIEW = "/WEB-INF/views/user/reports.jsp";
    private static final Pattern MONTH_PATTERN = Pattern.compile("^\\d{4}-\\d{2}$");

    private final ReportService reportService;

    public ReportServlet() {
        this(new ReportService());
    }

    public ReportServlet(ReportService reportService) {
        this.reportService = Objects.requireNonNull(reportService, "reportService must not be null");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        AppUser actor = requireUserActor(req, resp);
        if (actor == null) {
            return;
        }

        String monthRaw = trimToEmpty(req.getParameter("month"));
        String startRaw = trimToEmpty(req.getParameter("startDate"));
        String endRaw = trimToEmpty(req.getParameter("endDate"));

        req.setAttribute("filterMonth", monthRaw);
        req.setAttribute("filterStartDate", startRaw);
        req.setAttribute("filterEndDate", endRaw);

        boolean hasMonth = !monthRaw.isEmpty();
        boolean hasRange = !startRaw.isEmpty() || !endRaw.isEmpty();

        if (hasMonth && hasRange) {
            forwardError(req, resp, HttpServletResponse.SC_BAD_REQUEST,
                    "Specify either a month filter or a custom start/end date range, not both.");
            return;
        }

        final FinancialReport report;
        if (hasMonth) {
            YearMonth month = parseStrictYearMonth(monthRaw);
            if (month == null) {
                forwardError(req, resp, HttpServletResponse.SC_BAD_REQUEST,
                        "Month filter must use YYYY-MM format.");
                return;
            }
            try {
                report = reportService.generateUserReport(actor, month);
            } catch (UnauthorizedAccessException e) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
                return;
            } catch (IllegalArgumentException e) {
                forwardError(req, resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
                return;
            } catch (DataAccessException e) {
                resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Unable to generate financial report right now.");
                return;
            }
        } else if (hasRange) {
            if (startRaw.isEmpty() || endRaw.isEmpty()) {
                forwardError(req, resp, HttpServletResponse.SC_BAD_REQUEST,
                        "Both start date and end date are required for a custom date range.");
                return;
            }
            final LocalDate startDate;
            final LocalDate endDate;
            try {
                startDate = LocalDate.parse(startRaw);
                endDate = LocalDate.parse(endRaw);
            } catch (DateTimeParseException e) {
                forwardError(req, resp, HttpServletResponse.SC_BAD_REQUEST,
                        "Filter dates must use yyyy-MM-dd format.");
                return;
            }
            if (startDate.isAfter(endDate)) {
                forwardError(req, resp, HttpServletResponse.SC_BAD_REQUEST,
                        "Start date cannot be after end date.");
                return;
            }
            try {
                report = reportService.generateUserReport(actor, startDate, endDate);
            } catch (UnauthorizedAccessException e) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
                return;
            } catch (IllegalArgumentException e) {
                forwardError(req, resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
                return;
            } catch (DataAccessException e) {
                resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Unable to generate financial report right now.");
                return;
            }
        } else {
            YearMonth currentMonth = YearMonth.now();
            req.setAttribute("filterMonth", currentMonth.toString());
            try {
                report = reportService.generateUserReport(actor, currentMonth);
            } catch (UnauthorizedAccessException e) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
                return;
            } catch (IllegalArgumentException e) {
                forwardError(req, resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
                return;
            } catch (DataAccessException e) {
                resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Unable to generate financial report right now.");
                return;
            }
        }

        if (report != null) {
            req.setAttribute("report", report);
            req.setAttribute("totalExpenses", report.getTotalExpenses());
            req.setAttribute("monthlyExpenses", report.getMonthlyExpenses());
            req.setAttribute("expensesByCategory", report.getExpensesByCategory());
            req.setAttribute("topExpenseCategory", report.getTopExpenseCategory());
            req.setAttribute("budgetSummaries", report.getBudgetSummaries());
            req.setAttribute("goalSummary", report.getGoalSummary());
        }
        req.getRequestDispatcher(REPORTS_VIEW).forward(req, resp);
    }

    private static void forwardError(
            HttpServletRequest req,
            HttpServletResponse resp,
            int statusCode,
            String errorMessage
    ) throws ServletException, IOException {
        resp.setStatus(statusCode);
        req.setAttribute("errorMessage", errorMessage);
        req.getRequestDispatcher(REPORTS_VIEW).forward(req, resp);
    }

    private static AppUser requireUserActor(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Object rawActor = req.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
        if (!(rawActor instanceof AppUser actor) || actor.getRole() != Role.USER) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return null;
        }
        return actor;
    }

    private static YearMonth parseStrictYearMonth(String raw) {
        if (!MONTH_PATTERN.matcher(raw).matches()) {
            return null;
        }
        try {
            return YearMonth.parse(raw);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
