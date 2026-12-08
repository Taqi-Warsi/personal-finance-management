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
    <title>Login — FINORA</title>
    <%@ include file="/WEB-INF/views/includes/styles.jspf" %>
</head>
<body>
    <a href="#main-content" class="skip-link">Skip to main content</a>
    <div class="public-shell">
        <header class="public-header">
            <div class="public-header-inner">
                <a href="<%= HtmlEscaper.escape(ctx) %>/" class="finora-brand">
                    <span class="brand-square" aria-hidden="true">F</span>
                    <span class="brand-wordmark">FINORA</span>
                </a>
                <nav class="public-nav" aria-label="Account navigation">
                    <a class="public-login-link" href="<%= HtmlEscaper.escape(ctx) %>/">&larr; Back to Home</a>
                </nav>
            </div>
        </header>

        <main id="main-content" tabindex="-1" class="auth-wrap">
            <div class="auth-split">
                <section aria-label="FINORA Workspace Access">
                    <div class="eyebrow"><span class="eyebrow-dot" aria-hidden="true"></span> Authenticated Access</div>
                    <h1 class="auth-intro-title">Your Money.<br>Your Direction.</h1>
                    <p class="auth-intro-copy">A smarter way to track, manage, and grow your financial future. Sign in to access your role-specific ledger, budgets, and advisory workspace.</p>
                    <div class="auth-role-grid">
                        <div>
                            <div class="auth-role-label">User</div>
                            <p class="auth-role-desc">Expenses, budgets &amp; goals</p>
                        </div>
                        <div>
                            <div class="auth-role-label">Advisor</div>
                            <p class="auth-role-desc">Guidance &amp; client reviews</p>
                        </div>
                        <div>
                            <div class="auth-role-label">Admin</div>
                            <p class="auth-role-desc">Accounts &amp; feedback</p>
                        </div>
                    </div>
                </section>

                <section class="auth-card" aria-labelledby="login-heading">
                    <div class="auth-header">
                        <h2 id="login-heading">Sign in to FINORA</h2>
                        <p class="page-subtitle">Enter your registered email and password to start an authenticated session.</p>
                    </div>
                    <% if (successMessage != null && !successMessage.isBlank()) { %>
                        <p class="alert alert-success" role="status"><%= HtmlEscaper.escape(successMessage) %></p>
                    <% } %>
                    <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                        <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                    <% } %>
                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/login" data-disable-on-submit="true" class="auth-form">
                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                        <div class="form-group">
                            <label for="email">Email Address</label>
                            <input id="email" name="email" type="email" maxlength="150" autocomplete="email" required
                                   placeholder="you@finora.app" value="<%= HtmlEscaper.escape(email) %>">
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
                        <button type="submit" class="btn btn-primary" style="width: 100%; margin-top: 4px;">Login &rarr;</button>
                    </form>
                    <div class="auth-footer">
                        <span>New to FINORA?</span>
                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/register">Create Account</a>
                    </div>
                </section>
            </div>
        </main>

        <footer class="auth-bottom-bar">
            <div class="auth-bottom-inner">
                <span>&copy; 2026 FINORA. All rights reserved.</span>
                <span>Session-Protected Workspace</span>
            </div>
        </footer>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
</body>
</html>
