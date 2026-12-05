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
                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/login">Login</a>
            </nav>
        </header>
        <main id="main-content" tabindex="-1" class="auth-wrap">
            <div class="auth-card">
                <div class="auth-header">
                    <h1>Create your account</h1>
                    <p class="page-subtitle">Start tracking expenses, budgets, and savings goals.</p>
                </div>
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>
                <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/register" data-disable-on-submit="true" style="display: flex; flex-direction: column; gap: 14px;">
                    <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                    <div class="form-group">
                        <label for="name">Full name</label>
                        <input id="name" name="name" type="text" maxlength="100" autocomplete="name" required
                               placeholder="Your full name" value="<%= HtmlEscaper.escape(name) %>">
                    </div>
                    <div class="form-group">
                        <label for="email">Email address</label>
                        <input id="email" name="email" type="email" maxlength="150" autocomplete="email" required
                               placeholder="you@example.com" value="<%= HtmlEscaper.escape(email) %>">
                    </div>
                    <div class="form-group">
                        <label for="password">Password</label>
                        <div class="password-wrap">
                            <input id="password" name="password" type="password" minlength="8" maxlength="1024" autocomplete="new-password" required
                                   aria-describedby="password-hint" placeholder="Minimum 8 characters">
                            <button type="button" class="password-toggle" aria-label="Show password" aria-pressed="false" onclick="togglePassword('password', this)">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                            </button>
                        </div>
                        <span id="password-hint" class="field-hint">Use at least 8 characters. Passwords are salted and hashed with PBKDF2.</span>
                    </div>
                    <button type="submit" class="btn btn-primary" style="width: 100%; margin-top: 4px;">Create Account</button>
                </form>
                <div class="auth-footer">
                    <span>Already have an account? <a href="<%= HtmlEscaper.escape(ctx) %>/login">Log in</a></span>
                    <a href="<%= HtmlEscaper.escape(ctx) %>/">Back to Home</a>
                </div>
            </div>
        </main>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
</body>
</html>
