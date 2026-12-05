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
    <%@ include file="/WEB-INF/views/includes/styles.jspf" %>
</head>
<body>
    <a href="#main-content" class="skip-link">Skip to main content</a>
    <div class="public-shell">
        <header class="public-header">
            <a href="<%= HtmlEscaper.escape(ctx) %>/" class="sidebar-brand" style="padding: 0; border-bottom: none; color: inherit;">
                <span class="brand-mark" aria-hidden="true">PF</span>
                <div>
                    <div class="brand-title">FinTrack Pro</div>
                    <div class="brand-sub">Personal Finance Platform</div>
                </div>
            </a>
            <nav class="public-nav" aria-label="Account navigation">
                <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/register">Register</a>
            </nav>
        </header>
        <main id="main-content" tabindex="-1" class="auth-wrap">
            <div class="auth-card">
                <div class="auth-header">
                    <h1>Sign in to your workspace</h1>
                    <p class="page-subtitle">Enter your registered email and password to continue.</p>
                </div>
                <% if (successMessage != null && !successMessage.isBlank()) { %>
                    <p class="alert alert-success" role="status"><%= HtmlEscaper.escape(successMessage) %></p>
                <% } %>
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>
                <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/login" data-disable-on-submit="true" style="display: flex; flex-direction: column; gap: 14px;">
                    <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                    <div class="form-group">
                        <label for="email">Email address</label>
                        <input id="email" name="email" type="email" maxlength="150" autocomplete="email" required
                               placeholder="you@example.com" value="<%= HtmlEscaper.escape(email) %>">
                    </div>
                    <div class="form-group">
                        <label for="password">Password</label>
                        <div class="password-wrap">
                            <input id="password" name="password" type="password" maxlength="1024" autocomplete="current-password" required
                                   placeholder="Enter your password">
                            <button type="button" class="password-toggle" aria-label="Show password" aria-pressed="false" onclick="togglePassword('password', this)">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                            </button>
                        </div>
                    </div>
                    <button type="submit" class="btn btn-primary" style="width: 100%; margin-top: 4px;">Log in</button>
                </form>
                <div class="auth-footer">
                    <span>Need an account? <a href="<%= HtmlEscaper.escape(ctx) %>/register">Register</a></span>
                    <a href="<%= HtmlEscaper.escape(ctx) %>/">Back to Home</a>
                </div>
            </div>
        </main>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
</body>
</html>
