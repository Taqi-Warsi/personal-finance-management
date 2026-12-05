<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.BudgetReportItem" %>
<%@ page import="com.pfm.model.FinancialReport" %>
<%@ page import="com.pfm.model.GoalSummary" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.math.BigDecimal" %>
<%@ page import="java.math.RoundingMode" %>
<%@ page import="java.time.YearMonth" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Locale" %>
<%@ page import="java.util.Map" %>
<%
    String ctx = request.getContextPath();
    String errorMessage = (String) request.getAttribute("errorMessage");
    String filterMonth = (String) request.getAttribute("filterMonth");
    String filterStartDate = (String) request.getAttribute("filterStartDate");
    String filterEndDate = (String) request.getAttribute("filterEndDate");

    FinancialReport report = (FinancialReport) request.getAttribute("report");
    BigDecimal totalExpenses = (BigDecimal) request.getAttribute("totalExpenses");
    String topExpenseCategory = (String) request.getAttribute("topExpenseCategory");
    GoalSummary goalSummary = (GoalSummary) request.getAttribute("goalSummary");

    @SuppressWarnings("unchecked")
    Map<YearMonth, BigDecimal> monthlyExpenses = (Map<YearMonth, BigDecimal>) request.getAttribute("monthlyExpenses");
    @SuppressWarnings("unchecked")
    Map<String, BigDecimal> expensesByCategory = (Map<String, BigDecimal>) request.getAttribute("expensesByCategory");
    @SuppressWarnings("unchecked")
    List<BudgetReportItem> budgetSummaries = (List<BudgetReportItem>) request.getAttribute("budgetSummaries");

    String activeNav = "reports";
    String navRole = "USER";
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Financial Reports - Personal Finance Management Platform</title>
    <%@ include file="/WEB-INF/views/includes/styles.jspf" %>
</head>
<body>
    <div class="app-shell">
        <%@ include file="/WEB-INF/views/includes/sidebar.jspf" %>
        <div class="main-area">
            <header class="topbar">
                <div class="topbar-left">
                    <button id="mobileMenuBtn" type="button" class="mobile-menu-btn" aria-label="Open navigation" aria-expanded="false" onclick="toggleSidebar()">
                        <svg class="icon-lg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
                    </button>
                    <div>
                        <h1 class="page-title">Financial Reports</h1>
                        <p class="page-subtitle">Analyze spending by month, category, budget usage, and cumulative goals.</p>
                    </div>
                </div>
                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Manage Expenses</a>
            </header>
            <main id="main-content" tabindex="-1" class="content-wrap">
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <section class="card" aria-label="Report filters">
                    <div class="card-header">
                        <h2 class="card-title">Report Filters</h2>
                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/reports">Current Month</a>
                    </div>
                    <div class="form-grid">
                        <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/user/reports" class="form-group">
                            <label for="month">Filter by Month (YYYY-MM)</label>
                            <div class="inline-form">
                                <input id="month" name="month" type="text" maxlength="7" placeholder="2026-10"
                                       style="width: 140px;" value="<%= HtmlEscaper.escape(filterMonth) %>">
                                <button type="submit" class="btn btn-primary btn-sm">View Month Report</button>
                            </div>
                        </form>
                        <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/user/reports" class="form-group">
                            <label for="startDate">Filter by Custom Date Range</label>
                            <div class="inline-form">
                                <input id="startDate" name="startDate" type="date" style="width: auto;"
                                       value="<%= HtmlEscaper.escape(filterStartDate) %>">
                                <input id="endDate" name="endDate" type="date" style="width: auto;"
                                       value="<%= HtmlEscaper.escape(filterEndDate) %>">
                                <button type="submit" class="btn btn-primary btn-sm">View Range Report</button>
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/reports">Clear</a>
                            </div>
                        </form>
                    </div>
                </section>

                <% if (report != null) { %>
                    <section class="kpi-grid" aria-labelledby="summary-heading">
                        <div class="kpi-card">
                            <div class="kpi-top">
                                <span class="kpi-label">Reporting Period</span>
                                <span class="kpi-icon" aria-hidden="true">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                </span>
                            </div>
                            <div class="kpi-value" style="font-size: 16px;">
                                <%= HtmlEscaper.escape(report.getStartDate().toString()) %> to <%= HtmlEscaper.escape(report.getEndDate().toString()) %>
                            </div>
                            <div class="kpi-meta">Selected evaluation window</div>
                        </div>
                        <div class="kpi-card">
                            <div class="kpi-top">
                                <span class="kpi-label">Total Expenses</span>
                                <span class="kpi-icon" aria-hidden="true">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M6 3h12M6 8h12M6 13l8.5 8M6 13h3a4 4 0 0 0 0-8"/></svg>
                                </span>
                            </div>
                            <div class="kpi-value accent">&#8377;<%= HtmlEscaper.escape(totalExpenses != null ? totalExpenses.toPlainString() : "0.00") %></div>
                            <div class="kpi-meta">Total recorded in period</div>
                        </div>
                        <div class="kpi-card">
                            <div class="kpi-top">
                                <span class="kpi-label">Top Expense Category</span>
                                <span class="kpi-icon" aria-hidden="true">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M3 3v18h18"/><path d="M18 17V9"/><path d="M13 17V5"/><path d="M8 17v-3"/></svg>
                                </span>
                            </div>
                            <div class="kpi-value" style="font-size: 18px;">
                                <% if (topExpenseCategory != null && !topExpenseCategory.isBlank()) { %>
                                    <%= HtmlEscaper.escape(topExpenseCategory) %>
                                <% } else { %>
                                    —
                                <% } %>
                            </div>
                            <div class="kpi-meta">
                                <%= (topExpenseCategory != null && !topExpenseCategory.isBlank()) ? "Highest spend category" : "No expenses recorded for this period" %>
                            </div>
                        </div>
                    </section>

                    <section class="card" aria-labelledby="monthly-heading">
                        <div class="card-header">
                            <h2 id="monthly-heading" class="card-title">Monthly Expense Breakdown</h2>
                        </div>
                        <% if (monthlyExpenses == null || monthlyExpenses.isEmpty()) { %>
                            <div class="empty-state">
                                <strong>No monthly expense data</strong>
                                <span>No expenses were recorded for this reporting period.</span>
                            </div>
                        <% } else { %>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                        <tr>
                                            <th>Month</th>
                                            <th>Total Spent</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <% for (Map.Entry<YearMonth, BigDecimal> entry : monthlyExpenses.entrySet()) { %>
                                            <tr>
                                                <td class="num"><%= HtmlEscaper.escape(entry.getKey().toString()) %></td>
                                                <td class="num">&#8377;<%= HtmlEscaper.escape(entry.getValue().toPlainString()) %></td>
                                            </tr>
                                        <% } %>
                                    </tbody>
                                </table>
                            </div>
                        <% } %>
                    </section>

                    <section class="card" aria-labelledby="category-heading">
                        <div class="card-header">
                            <h2 id="category-heading" class="card-title">Expenses by Category</h2>
                        </div>
                        <% if (expensesByCategory == null || expensesByCategory.isEmpty()) { %>
                            <div class="empty-state">
                                <strong>No category expense data</strong>
                                <span>Record expenses to see category breakdowns here.</span>
                            </div>
                        <% } else { %>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                        <tr>
                                            <th>Category</th>
                                            <th>Share</th>
                                            <th>Total Spent</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <% for (Map.Entry<String, BigDecimal> entry : expensesByCategory.entrySet()) {
                                            double sharePct = 0.0;
                                            if (totalExpenses != null && totalExpenses.compareTo(BigDecimal.ZERO) > 0 && entry.getValue() != null) {
                                                sharePct = entry.getValue().multiply(BigDecimal.valueOf(100))
                                                        .divide(totalExpenses, 1, RoundingMode.HALF_UP).doubleValue();
                                            }
                                        %>
                                            <tr>
                                                <td><span class="badge badge-neutral"><%= HtmlEscaper.escape(entry.getKey()) %></span></td>
                                                <td>
                                                    <div class="util-wrap">
                                                        <div class="util-bar" aria-hidden="true">
                                                            <div class="util-fill" style="width: <%= String.format(Locale.ROOT, "%.1f", Math.min(100.0, sharePct)) %>%;"></div>
                                                        </div>
                                                        <span class="num" style="font-size: 12px;"><%= String.format(Locale.ROOT, "%.1f", sharePct) %>%</span>
                                                    </div>
                                                </td>
                                                <td class="num">&#8377;<%= HtmlEscaper.escape(entry.getValue().toPlainString()) %></td>
                                            </tr>
                                        <% } %>
                                    </tbody>
                                </table>
                            </div>
                        <% } %>
                    </section>

                    <section class="card" aria-labelledby="budget-heading">
                        <div class="card-header">
                            <h2 id="budget-heading" class="card-title">Budget Summary</h2>
                        </div>
                        <% if (budgetSummaries == null || budgetSummaries.isEmpty()) { %>
                            <div class="empty-state">
                                <strong>No budgets found</strong>
                                <span>No budgets were configured for this reporting period.</span>
                            </div>
                        <% } else { %>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                        <tr>
                                            <th>Month</th>
                                            <th>Category</th>
                                            <th>Limit</th>
                                            <th>Spent</th>
                                            <th>Remaining</th>
                                            <th>Utilization</th>
                                            <th>Status</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <% for (BudgetReportItem item : budgetSummaries) {
                                            BigDecimal usage = item.getUsagePercent();
                                            double pct = usage != null ? Math.min(100.0, Math.max(0.0, usage.doubleValue())) : 0.0;
                                            boolean isOver = item.isExceeded();
                                            boolean isWarn = !isOver && usage != null && usage.doubleValue() >= 80.0;
                                            String fillCls = isOver ? "is-over" : (isWarn ? "is-warn" : "");
                                        %>
                                            <tr>
                                                <td class="num"><%= HtmlEscaper.escape(item.getMonth()) %></td>
                                                <td><span class="badge badge-neutral"><%= HtmlEscaper.escape(item.getCategory()) %></span></td>
                                                <td class="num">&#8377;<%= HtmlEscaper.escape(item.getLimitAmount().toPlainString()) %></td>
                                                <td class="num">&#8377;<%= HtmlEscaper.escape(item.getSpentAmount().toPlainString()) %></td>
                                                <td class="num">&#8377;<%= HtmlEscaper.escape(item.getRemainingAmount().toPlainString()) %></td>
                                                <td>
                                                    <div class="util-wrap">
                                                        <div class="util-bar" aria-hidden="true">
                                                            <div class="util-fill <%= fillCls %>" style="width: <%= String.format(Locale.ROOT, "%.1f", pct) %>%;"></div>
                                                        </div>
                                                        <span class="num" style="font-size: 12px;"><%= HtmlEscaper.escape(usage.toPlainString()) %>%</span>
                                                    </div>
                                                </td>
                                                <td>
                                                    <% if (isOver) { %>
                                                        <span class="badge badge-danger">Exceeded</span>
                                                    <% } else if (isWarn) { %>
                                                        <span class="badge badge-warning">Near Limit</span>
                                                    <% } else { %>
                                                        <span class="badge badge-success">Within Limit</span>
                                                    <% } %>
                                                </td>
                                            </tr>
                                        <% } %>
                                    </tbody>
                                </table>
                            </div>
                        <% } %>
                    </section>

                    <section class="card" aria-labelledby="goals-heading">
                        <div class="card-header">
                            <h2 id="goals-heading" class="card-title">Cumulative Goal Summary</h2>
                        </div>
                        <% if (goalSummary == null || goalSummary.getTotalGoals() == 0) { %>
                            <div class="empty-state">
                                <strong>No financial goals recorded</strong>
                                <span>Create goals to track cumulative savings progress here.</span>
                            </div>
                        <% } else { %>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                        <tr>
                                            <th>Total Goals</th>
                                            <th>Active</th>
                                            <th>Completed</th>
                                            <th>Total Target</th>
                                            <th>Total Saved</th>
                                            <th>Total Remaining</th>
                                            <th>Overall Progress</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <tr>
                                            <td class="num"><%= goalSummary.getTotalGoals() %></td>
                                            <td class="num"><%= goalSummary.getActiveGoals() %></td>
                                            <td class="num"><%= goalSummary.getCompletedGoals() %></td>
                                            <td class="num">&#8377;<%= HtmlEscaper.escape(goalSummary.getTotalTargetAmount().toPlainString()) %></td>
                                            <td class="num">&#8377;<%= HtmlEscaper.escape(goalSummary.getTotalSavedAmount().toPlainString()) %></td>
                                            <td class="num">&#8377;<%= HtmlEscaper.escape(goalSummary.getTotalRemainingAmount().toPlainString()) %></td>
                                            <td class="num"><%= HtmlEscaper.escape(goalSummary.getOverallProgressPercent().toPlainString()) %>%</td>
                                        </tr>
                                    </tbody>
                                </table>
                            </div>
                        <% } %>
                    </section>
                <% } %>
            </main>
        </div>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
</body>
</html>
