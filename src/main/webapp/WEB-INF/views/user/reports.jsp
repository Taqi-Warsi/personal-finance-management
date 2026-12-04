<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.BudgetReportItem" %>
<%@ page import="com.pfm.model.FinancialReport" %>
<%@ page import="com.pfm.model.GoalSummary" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.math.BigDecimal" %>
<%@ page import="java.time.YearMonth" %>
<%@ page import="java.util.List" %>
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
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Financial Reports - Personal Finance Management Platform</title>
</head>
<body>
    <main>
        <h1>Financial Reports</h1>
        <p>
            <a href="<%= HtmlEscaper.escape(ctx) %>/">Back to Home</a> |
            <a href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Manage Expenses</a> |
            <a href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Manage Budgets</a> |
            <a href="<%= HtmlEscaper.escape(ctx) %>/user/goals">Manage Goals</a>
        </p>

        <% if (errorMessage != null && !errorMessage.isBlank()) { %>
            <p role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
        <% } %>

        <section aria-labelledby="month-filter-heading">
            <h2 id="month-filter-heading">Filter by Month</h2>
            <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/user/reports">
                <label for="month">Month (YYYY-MM)</label>
                <input id="month" name="month" type="text" maxlength="7" placeholder="2026-10"
                       value="<%= HtmlEscaper.escape(filterMonth) %>">
                <button type="submit">View Month Report</button>
                <a href="<%= HtmlEscaper.escape(ctx) %>/user/reports">Current Month</a>
            </form>
        </section>

        <section aria-labelledby="range-filter-heading">
            <h2 id="range-filter-heading">Filter by Custom Date Range</h2>
            <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/user/reports">
                <label for="startDate">Start Date</label>
                <input id="startDate" name="startDate" type="date"
                       value="<%= HtmlEscaper.escape(filterStartDate) %>">
                <label for="endDate">End Date</label>
                <input id="endDate" name="endDate" type="date"
                       value="<%= HtmlEscaper.escape(filterEndDate) %>">
                <button type="submit">View Range Report</button>
                <a href="<%= HtmlEscaper.escape(ctx) %>/user/reports">Clear</a>
            </form>
        </section>

        <% if (report != null) { %>
            <section aria-labelledby="summary-heading">
                <h2 id="summary-heading">Report Summary</h2>
                <p>
                    <strong>Reporting Period:</strong>
                    <%= HtmlEscaper.escape(report.getStartDate().toString()) %> to
                    <%= HtmlEscaper.escape(report.getEndDate().toString()) %>
                </p>
                <p>
                    <strong>Total Expenses:</strong>
                    <%= HtmlEscaper.escape(totalExpenses != null ? totalExpenses.toPlainString() : "0.00") %>
                </p>
                <p>
                    <strong>Top Expense Category:</strong>
                    <% if (topExpenseCategory != null && !topExpenseCategory.isBlank()) { %>
                        <%= HtmlEscaper.escape(topExpenseCategory) %>
                    <% } else { %>
                        No expenses recorded for this period.
                    <% } %>
                </p>
            </section>

            <section aria-labelledby="monthly-heading">
                <h2 id="monthly-heading">Monthly Expense Breakdown</h2>
                <% if (monthlyExpenses == null || monthlyExpenses.isEmpty()) { %>
                    <p>No monthly expense data for this period.</p>
                <% } else { %>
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
                                    <td><%= HtmlEscaper.escape(entry.getKey().toString()) %></td>
                                    <td><%= HtmlEscaper.escape(entry.getValue().toPlainString()) %></td>
                                </tr>
                            <% } %>
                        </tbody>
                    </table>
                <% } %>
            </section>

            <section aria-labelledby="category-heading">
                <h2 id="category-heading">Expenses by Category</h2>
                <% if (expensesByCategory == null || expensesByCategory.isEmpty()) { %>
                    <p>No category expense data for this period.</p>
                <% } else { %>
                    <table>
                        <thead>
                            <tr>
                                <th>Category</th>
                                <th>Total Spent</th>
                            </tr>
                        </thead>
                        <tbody>
                            <% for (Map.Entry<String, BigDecimal> entry : expensesByCategory.entrySet()) { %>
                                <tr>
                                    <td><%= HtmlEscaper.escape(entry.getKey()) %></td>
                                    <td><%= HtmlEscaper.escape(entry.getValue().toPlainString()) %></td>
                                </tr>
                            <% } %>
                        </tbody>
                    </table>
                <% } %>
            </section>

            <section aria-labelledby="budget-heading">
                <h2 id="budget-heading">Budget Summary</h2>
                <% if (budgetSummaries == null || budgetSummaries.isEmpty()) { %>
                    <p>No budgets found for this reporting period.</p>
                <% } else { %>
                    <table>
                        <thead>
                            <tr>
                                <th>Month</th>
                                <th>Category</th>
                                <th>Limit</th>
                                <th>Spent</th>
                                <th>Remaining</th>
                                <th>Usage %</th>
                                <th>Status</th>
                            </tr>
                        </thead>
                        <tbody>
                            <% for (BudgetReportItem item : budgetSummaries) { %>
                                <tr>
                                    <td><%= HtmlEscaper.escape(item.getMonth()) %></td>
                                    <td><%= HtmlEscaper.escape(item.getCategory()) %></td>
                                    <td><%= HtmlEscaper.escape(item.getLimitAmount().toPlainString()) %></td>
                                    <td><%= HtmlEscaper.escape(item.getSpentAmount().toPlainString()) %></td>
                                    <td><%= HtmlEscaper.escape(item.getRemainingAmount().toPlainString()) %></td>
                                    <td><%= HtmlEscaper.escape(item.getUsagePercent().toPlainString()) %>%</td>
                                    <td>
                                        <% if (item.isExceeded()) { %>
                                            <strong>Exceeded</strong>
                                        <% } else { %>
                                            Within Limit
                                        <% } %>
                                    </td>
                                </tr>
                            <% } %>
                        </tbody>
                    </table>
                <% } %>
            </section>

            <section aria-labelledby="goals-heading">
                <h2 id="goals-heading">Cumulative Goal Summary</h2>
                <% if (goalSummary == null || goalSummary.getTotalGoals() == 0) { %>
                    <p>No financial goals recorded.</p>
                <% } else { %>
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
                                <td><%= goalSummary.getTotalGoals() %></td>
                                <td><%= goalSummary.getActiveGoals() %></td>
                                <td><%= goalSummary.getCompletedGoals() %></td>
                                <td><%= HtmlEscaper.escape(goalSummary.getTotalTargetAmount().toPlainString()) %></td>
                                <td><%= HtmlEscaper.escape(goalSummary.getTotalSavedAmount().toPlainString()) %></td>
                                <td><%= HtmlEscaper.escape(goalSummary.getTotalRemainingAmount().toPlainString()) %></td>
                                <td><%= HtmlEscaper.escape(goalSummary.getOverallProgressPercent().toPlainString()) %>%</td>
                            </tr>
                        </tbody>
                    </table>
                <% } %>
            </section>
        <% } %>
    </main>
</body>
</html>
