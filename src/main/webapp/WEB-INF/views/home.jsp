<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%
    String ctx = request.getContextPath();
    String currentUserName = (String) request.getAttribute("currentUserName");
    String currentUserRole = (String) request.getAttribute("currentUserRole");
    String csrfToken = (String) request.getAttribute("csrfToken");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Online Personal Finance Management Platform</title>
</head>
<body>
    <main>
        <h1>Online Personal Finance Management Platform</h1>
        <% if (currentUserName != null) { %>
            <p>Signed in as <strong><%= HtmlEscaper.escape(currentUserName) %></strong>
                (<%= HtmlEscaper.escape(currentUserRole) %>).</p>
            <% if ("USER".equals(currentUserRole)) { %>
                <p>
                    <a href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Manage Expenses</a> |
                    <a href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Manage Budgets</a> |
                    <a href="<%= HtmlEscaper.escape(ctx) %>/user/goals">Manage Goals</a> |
                    <a href="<%= HtmlEscaper.escape(ctx) %>/user/reports">View Reports</a>
                </p>
            <% } %>
            <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/logout">
                <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                <button type="submit">Log out</button>
            </form>
        <% } else { %>
            <p>Application deployment is active.</p>
            <p>
                <a href="<%= HtmlEscaper.escape(ctx) %>/login">Login</a> |
                <a href="<%= HtmlEscaper.escape(ctx) %>/register">Register</a>
            </p>
        <% } %>
    </main>
</body>
</html>
