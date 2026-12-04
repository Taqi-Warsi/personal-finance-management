<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.Goal" %>
<%@ page import="com.pfm.model.GoalStatus" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.math.BigDecimal" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Map" %>
<%
    String ctx = request.getContextPath();
    String csrfToken = (String) request.getAttribute("csrfToken");
    String successMessage = (String) request.getAttribute("successMessage");
    String warningMessage = (String) request.getAttribute("warningMessage");
    String errorMessage = (String) request.getAttribute("errorMessage");

    Goal editGoal = (Goal) request.getAttribute("editGoal");
    Integer editGoalIdAttr = (Integer) request.getAttribute("editGoalId");
    boolean isEditing = (editGoal != null) || (editGoalIdAttr != null);
    int formGoalId = editGoal != null ? editGoal.getId()
            : (editGoalIdAttr != null ? editGoalIdAttr : 0);

    String formGoalName = (String) request.getAttribute("formGoalName");
    String formDescription = (String) request.getAttribute("formDescription");
    String formTargetAmount = (String) request.getAttribute("formTargetAmount");
    String formDeadline = (String) request.getAttribute("formDeadline");

    if (editGoal != null) {
        if (formGoalName == null) formGoalName = editGoal.getGoalName();
        if (formDescription == null) formDescription = editGoal.getDescription();
        if (formTargetAmount == null && editGoal.getTargetAmount() != null) {
            formTargetAmount = editGoal.getTargetAmount().toPlainString();
        }
        if (formDeadline == null && editGoal.getDeadline() != null) {
            formDeadline = editGoal.getDeadline().toString();
        }
    }

    @SuppressWarnings("unchecked")
    List<Goal> goals = (List<Goal>) request.getAttribute("goals");
    @SuppressWarnings("unchecked")
    Map<Integer, BigDecimal> remainingAmounts = (Map<Integer, BigDecimal>) request.getAttribute("remainingAmounts");
    @SuppressWarnings("unchecked")
    Map<Integer, BigDecimal> progressPercents = (Map<Integer, BigDecimal>) request.getAttribute("progressPercents");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Manage Goals - Personal Finance Management Platform</title>
</head>
<body>
    <main>
        <h1>Manage Financial Goals</h1>
        <p>
            <a href="<%= HtmlEscaper.escape(ctx) %>/">Back to Home</a> |
            <a href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Manage Expenses</a> |
            <a href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Manage Budgets</a>
        </p>

        <% if (successMessage != null && !successMessage.isBlank()) { %>
            <p role="status"><%= HtmlEscaper.escape(successMessage) %></p>
        <% } %>
        <% if (warningMessage != null && !warningMessage.isBlank()) { %>
            <p role="status"><strong><%= HtmlEscaper.escape(warningMessage) %></strong></p>
        <% } %>
        <% if (errorMessage != null && !errorMessage.isBlank()) { %>
            <p role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
        <% } %>

        <section aria-labelledby="goal-form-heading">
            <h2 id="goal-form-heading"><%= isEditing ? "Edit Goal" : "Create Goal" %></h2>
            <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/goals">
                <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                <input type="hidden" name="action" value="<%= isEditing ? "update" : "create" %>">
                <% if (isEditing) { %>
                    <input type="hidden" name="goalId" value="<%= formGoalId %>">
                <% } %>
                <div>
                    <label for="goalName">Goal Name</label>
                    <input id="goalName" name="goalName" type="text" maxlength="100" required
                           value="<%= HtmlEscaper.escape(formGoalName) %>">
                </div>
                <div>
                    <label for="description">Description</label>
                    <input id="description" name="description" type="text" maxlength="255"
                           value="<%= HtmlEscaper.escape(formDescription) %>">
                </div>
                <div>
                    <label for="targetAmount">Target Amount</label>
                    <input id="targetAmount" name="targetAmount" type="text" inputmode="decimal" required
                           placeholder="0.00" value="<%= HtmlEscaper.escape(formTargetAmount) %>">
                </div>
                <div>
                    <label for="deadline">Deadline (Optional)</label>
                    <input id="deadline" name="deadline" type="date"
                           value="<%= HtmlEscaper.escape(formDeadline) %>">
                </div>
                <button type="submit"><%= isEditing ? "Update Goal" : "Create Goal" %></button>
                <% if (isEditing) { %>
                    <a href="<%= HtmlEscaper.escape(ctx) %>/user/goals">Cancel</a>
                <% } %>
            </form>
        </section>

        <section aria-labelledby="goal-list-heading">
            <h2 id="goal-list-heading">Your Financial Goals</h2>
            <% if (goals == null || goals.isEmpty()) { %>
                <p>No financial goals recorded.</p>
            <% } else { %>
                <table>
                    <thead>
                        <tr>
                            <th>Goal</th>
                            <th>Description</th>
                            <th>Target</th>
                            <th>Saved</th>
                            <th>Remaining</th>
                            <th>Progress</th>
                            <th>Deadline</th>
                            <th>Status</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
                        <% for (Goal g : goals) {
                            BigDecimal rem = remainingAmounts != null ? remainingAmounts.get(g.getId()) : null;
                            BigDecimal prog = progressPercents != null ? progressPercents.get(g.getId()) : null;
                            boolean isCompleted = g.getStatus() == GoalStatus.COMPLETED;
                        %>
                            <tr>
                                <td><%= HtmlEscaper.escape(g.getGoalName()) %></td>
                                <td><%= HtmlEscaper.escape(g.getDescription()) %></td>
                                <td><%= HtmlEscaper.escape(g.getTargetAmount() != null ? g.getTargetAmount().toPlainString() : "") %></td>
                                <td><%= HtmlEscaper.escape(g.getSavedAmount() != null ? g.getSavedAmount().toPlainString() : "0.00") %></td>
                                <td><%= HtmlEscaper.escape(rem != null ? rem.toPlainString() : "0.00") %></td>
                                <td>
                                    <progress max="100" value="<%= HtmlEscaper.escape(prog != null ? prog.toPlainString() : "0.00") %>"></progress>
                                    <%= HtmlEscaper.escape(prog != null ? prog.toPlainString() : "0.00") %>%
                                </td>
                                <td><%= HtmlEscaper.escape(g.getDeadline() != null ? g.getDeadline().toString() : "—") %></td>
                                <td><strong><%= HtmlEscaper.escape(g.getStatus() != null ? g.getStatus().name() : "") %></strong></td>
                                <td>
                                    <a href="<%= HtmlEscaper.escape(ctx) %>/user/goals?editId=<%= g.getId() %>">Edit</a>
                                    <% if (!isCompleted) { %>
                                        <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/goals" style="display:inline;">
                                            <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                                            <input type="hidden" name="action" value="contribute">
                                            <input type="hidden" name="goalId" value="<%= g.getId() %>">
                                            <label for="contrib-<%= g.getId() %>">Add</label>
                                            <input id="contrib-<%= g.getId() %>" name="contribution" type="text"
                                                   inputmode="decimal" size="8" placeholder="0.00" required>
                                            <button type="submit">Add Savings</button>
                                        </form>
                                    <% } %>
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
