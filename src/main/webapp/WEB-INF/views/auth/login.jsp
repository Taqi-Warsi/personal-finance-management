<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%
    String ctx = request.getContextPath();
    String csrfToken = (String) request.getAttribute("csrfToken");
    String errorMessage = (String) request.getAttribute("errorMessage");
    String successMessage = (String) request.getAttribute("successMessage");
    String email = (String) request.getAttribute("email");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Login - Personal Finance Management Platform</title>
</head>
<body>
    <main>
        <h1>Login</h1>
        <% if (successMessage != null && !successMessage.isBlank()) { %>
            <p role="status"><%= HtmlEscaper.escape(successMessage) %></p>
        <% } %>
        <% if (errorMessage != null && !errorMessage.isBlank()) { %>
            <p role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
        <% } %>
        <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/login">
            <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
            <div>
                <label for="email">Email</label>
                <input id="email" name="email" type="email" maxlength="150" required
                       value="<%= HtmlEscaper.escape(email) %>">
            </div>
            <div>
                <label for="password">Password</label>
                <input id="password" name="password" type="password" maxlength="1024" required>
            </div>
            <button type="submit">Log in</button>
        </form>
        <p>Need an account? <a href="<%= HtmlEscaper.escape(ctx) %>/register">Register</a></p>
        <p><a href="<%= HtmlEscaper.escape(ctx) %>/">Back to Home</a></p>
    </main>
</body>
</html>
