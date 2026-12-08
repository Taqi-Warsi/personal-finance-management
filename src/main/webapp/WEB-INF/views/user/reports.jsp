<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.AppUser" %>
<%@ page import="com.pfm.model.BudgetReportItem" %>
<%@ page import="com.pfm.model.FinancialReport" %>
<%@ page import="com.pfm.model.GoalSummary" %>
<%@ page import="com.pfm.web.filter.AuthenticationFilter" %>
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
    AppUser actor = (AppUser) request.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
    String actorName = actor != null && actor.getName() != null ? actor.getName() : "User";
    String actorEmail = actor != null && actor.getEmail() != null ? actor.getEmail() : "";
    String actorInitials = !actorName.isBlank() ? actorName.trim().substring(0, 1).toUpperCase(Locale.ROOT) : "U";

    String periodLabel = "Current Month";
    if (filterMonth != null && !filterMonth.isBlank()) {
        periodLabel = filterMonth;
    } else if (filterStartDate != null && !filterStartDate.isBlank() && filterEndDate != null && !filterEndDate.isBlank()) {
        periodLabel = filterStartDate + " – " + filterEndDate;
    }
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Monthly Reports — FINORA</title>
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
                        <div class="topbar-crumb">FINORA / USER / <strong>REPORTS</strong></div>
                        <h1 class="topbar-title">Monthly Reports</h1>
                    </div>
                </div>
                <div class="topbar-right">
                    <span class="badge">ROLE: USER</span>
                    <div class="topbar-user">
                        <span class="user-avatar" aria-hidden="true"><%= HtmlEscaper.escape(actorInitials) %></span>
                        <div>
                            <div class="user-meta-name"><%= HtmlEscaper.escape(actorName) %></div>
                            <% if (!actorEmail.isBlank()) { %>
                                <div class="user-meta-email"><%= HtmlEscaper.escape(actorEmail) %></div>
                            <% } %>
                        </div>
                    </div>
                </div>
            </header>

            <main id="main-content" tabindex="-1" class="content-wrap">
                <div class="workspace-header">
                    <div>
                        <h2 class="workspace-title">Monthly Reports</h2>
                        <p class="workspace-subtitle">Review structured statements summarizing recorded expenses, category allocations, budgets, and goals in &#8377;.</p>
                    </div>
                    <div class="period-box">
                        <div class="period-box-label">Reporting Period</div>
                        <div class="period-box-value"><%= HtmlEscaper.escape(periodLabel) %></div>
                    </div>
                </div>

                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <section class="card" aria-label="Report filters">
                    <div class="card-header">
                        <h3 class="card-title">Filter Reporting Window</h3>
                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/reports">Current Month</a>
                    </div>
                    <div class="form-grid">
                        <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/user/reports" class="form-group">
                            <label for="month">Filter by Month (YYYY-MM)</label>
                            <div class="inline-form">
                                <input id="month" name="month" type="text" maxlength="7" placeholder="2026-12"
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
                    <section class="kpi-grid" aria-label="Report summary">
                        <div class="kpi-card">
                            <div class="kpi-top">
                                <span class="kpi-label">Total Expenses</span>
                                <span class="kpi-icon" aria-hidden="true">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M6 3h12M6 8h12M6 13l8.5 8M6 13h3a4 4 0 0 0 0-8"/></svg>
                                </span>
                            </div>
                            <div class="kpi-value">&#8377;<%= HtmlEscaper.escape(totalExpenses != null ? totalExpenses.toPlainString() : "0.00") %></div>
                            <div class="kpi-meta"><%= HtmlEscaper.escape(report.getStartDate().toString()) %> to <%= HtmlEscaper.escape(report.getEndDate().toString()) %></div>
                        </div>
                        <div class="kpi-card">
                            <div class="kpi-top">
                                <span class="kpi-label">Top Expense Category</span>
                                <span class="kpi-icon" aria-hidden="true">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M3 3v18h18"/><path d="M18 17V9"/><path d="M13 17V5"/><path d="M8 17v-3"/></svg>
                                </span>
                            </div>
                            <div class="kpi-value" style="font-size: 20px;">
                                <%= (topExpenseCategory != null && !topExpenseCategory.isBlank()) ? HtmlEscaper.escape(topExpenseCategory) : "—" %>
                            </div>
                            <div class="kpi-meta"><%= (topExpenseCategory != null && !topExpenseCategory.isBlank()) ? "Highest spend category" : "No expenses recorded" %></div>
                        </div>
                        <div class="kpi-card">
                            <div class="kpi-top">
                                <span class="kpi-label">Active Budgets</span>
                                <span class="kpi-icon" aria-hidden="true">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2v20M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>
                                </span>
                            </div>
                            <div class="kpi-value"><%= budgetSummaries != null ? budgetSummaries.size() : 0 %></div>
                            <div class="kpi-meta">Categories in statement</div>
                        </div>
                        <div class="kpi-card">
                            <div class="kpi-top">
                                <span class="kpi-label">Goal Progress</span>
                                <span class="kpi-icon" aria-hidden="true">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/></svg>
                                </span>
                            </div>
                            <div class="kpi-value accent">
                                <%= (goalSummary != null && goalSummary.getOverallProgressPercent() != null)
                                        ? HtmlEscaper.escape(goalSummary.getOverallProgressPercent().toPlainString()) + "%"
                                        : "0.00%" %>
                            </div>
                            <div class="kpi-meta"><%= goalSummary != null ? goalSummary.getCompletedGoals() + " of " + goalSummary.getTotalGoals() + " goals completed" : "No goals recorded" %></div>
                        </div>
                    </section>

                    <div class="split-grid-2">
                        <section class="card" aria-labelledby="monthly-heading">
                            <div class="card-header">
                                <h3 id="monthly-heading" class="card-title">Monthly Expense Breakdown</h3>
                            </div>
                            <% if (monthlyExpenses == null || monthlyExpenses.isEmpty()) { %>
                                <div class="empty-state">
                                    <strong>No monthly expense data</strong>
                                    <span>No expenses were recorded for this reporting period.</span>
                                </div>
                            <% } else {
                                BigDecimal maxMonthly = BigDecimal.ZERO;
                                for (BigDecimal val : monthlyExpenses.values()) {
                                    if (val != null && val.compareTo(maxMonthly) > 0) maxMonthly = val;
                                }
                                int idx = 0;
                                int totalMonths = monthlyExpenses.size();
                            %>
                                <div class="bar-chart" aria-label="Monthly expense bar chart">
                                    <% for (Map.Entry<YearMonth, BigDecimal> entry : monthlyExpenses.entrySet()) {
                                        idx++;
                                        double barPct = 0.0;
                                        if (maxMonthly.compareTo(BigDecimal.ZERO) > 0 && entry.getValue() != null) {
                                            barPct = entry.getValue().multiply(BigDecimal.valueOf(100))
                                                    .divide(maxMonthly, 1, RoundingMode.HALF_UP).doubleValue();
                                        }
                                        int heightPx = Math.max(8, (int) Math.round(barPct * 1.15));
                                    %>
                                        <div class="bar-col<%= idx == totalMonths ? " is-latest" : "" %>">
                                            <span class="bar-val">&#8377;<%= HtmlEscaper.escape(entry.getValue().toPlainString()) %></span>
                                            <div class="bar-rect" style="height: <%= heightPx %>px;"></div>
                                            <span class="bar-label"><%= HtmlEscaper.escape(entry.getKey().toString()) %></span>
                                        </div>
                                    <% } %>
                                </div>
                                <div class="table-wrap">
                                    <table>
                                        <thead>
                                            <tr>
                                                <th>Month</th>
                                                <th class="num">Total Spent</th>
                                            </tr>
                                        </thead>
                                        <tbody>
                                            <% for (Map.Entry<YearMonth, BigDecimal> entry : monthlyExpenses.entrySet()) { %>
                                                <tr>
                                                    <td class="num" style="text-align: left;"><%= HtmlEscaper.escape(entry.getKey().toString()) %></td>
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
                                <h3 id="category-heading" class="card-title">Expense Category Breakdown</h3>
                            </div>
                            <% if (expensesByCategory == null || expensesByCategory.isEmpty()) { %>
                                <div class="empty-state">
                                    <strong>No category expense data</strong>
                                    <span>Record expenses to see category breakdowns here.</span>
                                </div>
                            <% } else { %>
                                <div class="cat-breakdown-list">
                                    <% boolean firstCat = true;
                                       for (Map.Entry<String, BigDecimal> entry : expensesByCategory.entrySet()) {
                                        double sharePct = 0.0;
                                        if (totalExpenses != null && totalExpenses.compareTo(BigDecimal.ZERO) > 0 && entry.getValue() != null) {
                                            sharePct = entry.getValue().multiply(BigDecimal.valueOf(100))
                                                    .divide(totalExpenses, 1, RoundingMode.HALF_UP).doubleValue();
                                        }
                                    %>
                                        <div class="cat-breakdown-row">
                                            <div class="cat-breakdown-top">
                                                <span><%= HtmlEscaper.escape(entry.getKey()) %></span>
                                                <span class="cat-breakdown-amt">&#8377;<%= HtmlEscaper.escape(entry.getValue().toPlainString()) %> (<%= String.format(Locale.ROOT, "%.1f", sharePct) %>%)</span>
                                            </div>
                                            <div class="util-bar" aria-hidden="true">
                                                <div class="util-fill<%= firstCat ? " is-over" : "" %>" style="width: <%= String.format(Locale.ROOT, "%.1f", Math.min(100.0, sharePct)) %>%;"></div>
                                            </div>
                                        </div>
                                    <% firstCat = false;
                                       } %>
                                </div>
                                <div style="margin-top: 20px; padding-top: 14px; border-top: 1px solid var(--border); display: flex; justify-content: space-between; font-family: var(--font-mono); font-size: 12px;">
                                    <span style="color: var(--text-muted);">TOTAL CATEGORIZED</span>
                                    <strong style="color: var(--text-strong);">&#8377;<%= HtmlEscaper.escape(totalExpenses != null ? totalExpenses.toPlainString() : "0.00") %></strong>
                                </div>
                            <% } %>
                        </section>
                    </div>

                    <section class="card" aria-labelledby="budget-heading">
                        <div class="card-header">
                            <h3 id="budget-heading" class="card-title">Monthly Category Statement</h3>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Manage Budgets</a>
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
                                            <th class="num">Allocated Budget</th>
                                            <th class="num">Actual Spent</th>
                                            <th class="num">Remaining</th>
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
                                                <td class="num" style="text-align: left;"><%= HtmlEscaper.escape(item.getMonth()) %></td>
                                                <td><span class="badge badge-neutral"><%= HtmlEscaper.escape(item.getCategory()) %></span></td>
                                                <td class="num">&#8377;<%= HtmlEscaper.escape(item.getLimitAmount().toPlainString()) %></td>
                                                <td class="num">&#8377;<%= HtmlEscaper.escape(item.getSpentAmount().toPlainString()) %></td>
                                                <td class="num" style="color: <%= isOver ? "var(--danger-text)" : "var(--emerald-text)" %>;">&#8377;<%= HtmlEscaper.escape(item.getRemainingAmount().toPlainString()) %></td>
                                                <td>
                                                    <div class="util-wrap">
                                                        <div class="util-bar" aria-hidden="true">
                                                            <div class="util-fill <%= fillCls %>" style="width: <%= String.format(Locale.ROOT, "%.1f", pct) %>%;"></div>
                                                        </div>
                                                        <span class="num" style="font-size: 12px; text-align: left;"><%= HtmlEscaper.escape(usage.toPlainString()) %>%</span>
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
                            <h3 id="goals-heading" class="card-title">Cumulative Goal Summary</h3>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/goals">Manage Goals</a>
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
                                            <th class="num">Total Goals</th>
                                            <th class="num">Active</th>
                                            <th class="num">Completed</th>
                                            <th class="num">Total Target</th>
                                            <th class="num">Total Saved</th>
                                            <th class="num">Total Remaining</th>
                                            <th class="num">Overall Progress</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <tr>
                                            <td class="num"><%= goalSummary.getTotalGoals() %></td>
                                            <td class="num"><%= goalSummary.getActiveGoals() %></td>
                                            <td class="num"><%= goalSummary.getCompletedGoals() %></td>
                                            <td class="num">&#8377;<%= HtmlEscaper.escape(goalSummary.getTotalTargetAmount().toPlainString()) %></td>
                                            <td class="num" style="color: var(--emerald-text);">&#8377;<%= HtmlEscaper.escape(goalSummary.getTotalSavedAmount().toPlainString()) %></td>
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
