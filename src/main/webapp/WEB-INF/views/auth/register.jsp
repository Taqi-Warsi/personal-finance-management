<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%
    String ctx = request.getContextPath();
    String csrfToken = (String) request.getAttribute("csrfToken");
    String errorMessage = (String) request.getAttribute("errorMessage");
    String name = (String) request.getAttribute("name");
    String email = (String) request.getAttribute("email");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Register - Personal Finance Management Platform</title>
</head>
<body>
    <main>
        <h1>Create Account</h1>
        <% if (errorMessage != null && !errorMessage.isBlank()) { %>
            <p role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
        <% } %>
        <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/register">
            <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
            <div>
                <label for="name">Name</label>
                <input id="name" name="name" type="text" maxlength="100" required
                       value="<%= HtmlEscaper.escape(name) %>">
            </div>
            <div>
                <label for="email">Email</label>
                <input id="email" name="email" type="email" maxlength="150" required
                       value="<%= HtmlEscaper.escape(email) %>">
            </div>
            <div>
                <label for="password">Password</label>
                <input id="password" name="password" type="password" minlength="8" maxlength="1024" required>
            </div>
            <button type="submit">Register</button>
        </form>
        <p>Already have an account? <a href="<%= HtmlEscaper.escape(ctx) %>/login">Log in</a></p>
        <p><a href="<%= HtmlEscaper.escape(ctx) %>/">Back to Home</a></p>
    </main>
</body>
</html>
