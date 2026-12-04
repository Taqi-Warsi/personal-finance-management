<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.Budget" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.util.List" %>
<%
    String ctx = request.getContextPath();
    String csrfToken = (String) request.getAttribute("csrfToken");
    String successMessage = (String) request.getAttribute("successMessage");
    String warningMessage = (String) request.getAttribute("warningMessage");
    String errorMessage = (String) request.getAttribute("errorMessage");
    String filterMonth = (String) request.getAttribute("filterMonth");

    Budget editBudget = (Budget) request.getAttribute("editBudget");
    Integer editBudgetIdAttr = (Integer) request.getAttribute("editBudgetId");
    boolean isEditing = (editBudget != null) || (editBudgetIdAttr != null);
    int formBudgetId = editBudget != null ? editBudget.getId()
            : (editBudgetIdAttr != null ? editBudgetIdAttr : 0);

    String formCategory = (String) request.getAttribute("formCategory");
    String formMonth = (String) request.getAttribute("formMonth");
    String formLimitAmount = (String) request.getAttribute("formLimitAmount");

    if (editBudget != null && formLimitAmount == null && editBudget.getLimitAmount() != null) {
        formLimitAmount = editBudget.getLimitAmount().toPlainString();
    }

    @SuppressWarnings("unchecked")
    List<Budget> budgets = (List<Budget>) request.getAttribute("budgets");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Manage Budgets - Personal Finance Management Platform</title>
</head>
<body>
    <main>
        <h1>Manage Budgets</h1>
        <p>
            <a href="<%= HtmlEscaper.escape(ctx) %>/">Back to Home</a> |
            <a href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Manage Expenses</a>
        </p>

        <% if (successMessage != null && !successMessage.isBlank()) { %>
            <p role="status"><%= HtmlEscaper.escape(successMessage) %></p>
        <% } %>
        <% if (warningMessage != null && !warningMessage.isBlank()) { %>
            <p role="alert"><strong><%= HtmlEscaper.escape(warningMessage) %></strong></p>
        <% } %>
        <% if (errorMessage != null && !errorMessage.isBlank()) { %>
            <p role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
        <% } %>

        <section aria-labelledby="budget-form-heading">
            <h2 id="budget-form-heading"><%= isEditing ? "Edit Budget Limit" : "Create Budget" %></h2>
            <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/budgets">
                <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                <input type="hidden" name="action" value="<%= isEditing ? "update" : "create" %>">
                <% if (isEditing) { %>
                    <input type="hidden" name="budgetId" value="<%= formBudgetId %>">
                    <% if (editBudget != null) { %>
                        <p>
                            <strong>Category:</strong> <%= HtmlEscaper.escape(editBudget.getCategory()) %> |
                            <strong>Month:</strong> <%= HtmlEscaper.escape(editBudget.getMonth()) %> |
                            <strong>Spent:</strong> <%= HtmlEscaper.escape(editBudget.getSpentAmount() != null ? editBudget.getSpentAmount().toPlainString() : "0.00") %> |
                            <strong>Remaining:</strong> <%= HtmlEscaper.escape(editBudget.getRemainingAmount().toPlainString()) %>
                            <% if (editBudget.isExceeded()) { %>
                                (<strong>Exceeded</strong>)
                            <% } %>
                        </p>
                    <% } %>
                <% } else { %>
                    <div>
                        <label for="category">Category</label>
                        <input id="category" name="category" type="text" maxlength="50" required
                               value="<%= HtmlEscaper.escape(formCategory) %>">
                    </div>
                    <div>
                        <label for="month">Month (YYYY-MM)</label>
                        <input id="month" name="month" type="text" maxlength="7" required
                               placeholder="2026-10" value="<%= HtmlEscaper.escape(formMonth) %>">
                    </div>
                <% } %>
                <div>
                    <label for="limitAmount">Budget Limit</label>
                    <input id="limitAmount" name="limitAmount" type="text" inputmode="decimal" required
                           placeholder="0.00" value="<%= HtmlEscaper.escape(formLimitAmount) %>">
                </div>
                <button type="submit"><%= isEditing ? "Update Limit" : "Create Budget" %></button>
                <% if (isEditing) { %>
                    <a href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Cancel</a>
                <% } %>
            </form>
        </section>

        <section aria-labelledby="filter-heading">
            <h2 id="filter-heading">Filter by Month</h2>
            <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/user/budgets">
                <label for="filterMonth">Month (YYYY-MM)</label>
                <input id="filterMonth" name="month" type="text" maxlength="7" placeholder="2026-10"
                       value="<%= HtmlEscaper.escape(filterMonth) %>">
                <button type="submit">Filter</button>
                <a href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Clear</a>
            </form>
        </section>

        <section aria-labelledby="budget-list-heading">
            <h2 id="budget-list-heading">Your Budgets</h2>
            <% if (budgets == null || budgets.isEmpty()) { %>
                <p>No budgets recorded.</p>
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
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
                        <% for (Budget b : budgets) { %>
                            <tr>
                                <td><%= HtmlEscaper.escape(b.getMonth()) %></td>
                                <td><%= HtmlEscaper.escape(b.getCategory()) %></td>
                                <td><%= HtmlEscaper.escape(b.getLimitAmount() != null ? b.getLimitAmount().toPlainString() : "") %></td>
                                <td><%= HtmlEscaper.escape(b.getSpentAmount() != null ? b.getSpentAmount().toPlainString() : "0.00") %></td>
                                <td><%= HtmlEscaper.escape(b.getRemainingAmount().toPlainString()) %></td>
                                <td><%= HtmlEscaper.escape(b.getUsagePercent().toPlainString()) %>%</td>
                                <td>
                                    <% if (b.isExceeded()) { %>
                                        <strong>Exceeded</strong>
                                    <% } else { %>
                                        Within Limit
                                    <% } %>
                                </td>
                                <td>
                                    <a href="<%= HtmlEscaper.escape(ctx) %>/user/budgets?editId=<%= b.getId() %>">Edit Limit</a>
                                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/budgets" style="display:inline;">
                                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                                        <input type="hidden" name="action" value="delete">
                                        <input type="hidden" name="budgetId" value="<%= b.getId() %>">
                                        <button type="submit">Delete</button>
                                    </form>
                                </td>
                            </tr>
                        <% } %>
                    </tbody>
                </table>
            <% } %>
        </section>
    </main>
</body>
</html>
