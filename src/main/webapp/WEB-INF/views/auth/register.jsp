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
    <title>Register — FINORA</title>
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
                <section aria-label="Personal Account Registration">
                    <div class="eyebrow"><span class="eyebrow-dot" aria-hidden="true"></span> New Personal Account</div>
                    <h1 class="auth-intro-title">Establish your<br>personal ledger.</h1>
                    <p class="auth-intro-copy">A smarter way to track, manage, and grow your financial future. Register a personal account to record expenses, allocate budgets, and set measurable goals.</p>
                    <div class="auth-note-bar">
                        <svg class="icon auth-note-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                        <span>Public registration provisions a standard User account. Advisor and Administrator accounts are provisioned internally.</span>
                    </div>
                </section>

                <section class="auth-card" aria-labelledby="register-heading">
                    <div class="auth-header">
                        <h2 id="register-heading">Create Account</h2>
                        <p class="page-subtitle">Complete the fields below to initialize your FINORA workspace.</p>
                    </div>
                    <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                        <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                    <% } %>
                    <p id="confirmPasswordError" class="alert alert-error" role="alert" hidden></p>
                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/register" data-disable-on-submit="true" class="auth-form">
                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                        <div class="form-group">
                            <label for="name">Full Name</label>
                            <input id="name" name="name" type="text" maxlength="100" autocomplete="name" required
                                   placeholder="Your full name" value="<%= HtmlEscaper.escape(name) %>">
                        </div>
                        <div class="form-group">
                            <label for="email">Email Address</label>
                            <input id="email" name="email" type="email" maxlength="150" autocomplete="email" required
                                   placeholder="you@finora.app" value="<%= HtmlEscaper.escape(email) %>">
                        </div>
                        <div class="form-group">
                            <label for="password">Password</label>
                            <div class="password-wrap">
                                <input id="password" name="password" type="password" minlength="8" maxlength="1024" autocomplete="new-password" required
                                       placeholder="Minimum 8 characters">
                                <button type="button" class="password-toggle" aria-label="Show password" aria-pressed="false" onclick="togglePassword('password', this)">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                </button>
                            </div>
                        </div>
                        <div class="form-group">
                            <label for="confirmPassword">Confirm Password</label>
                            <div class="password-wrap">
                                <input id="confirmPassword" type="password" minlength="8" maxlength="1024" autocomplete="new-password" required
                                       placeholder="Re-enter your password">
                                <button type="button" class="password-toggle" aria-label="Show password" aria-pressed="false" onclick="togglePassword('confirmPassword', this)">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                </button>
                            </div>
                        </div>
                        <button type="submit" class="btn btn-primary" style="width: 100%; margin-top: 4px;">Create Account &rarr;</button>
                    </form>
                    <div class="auth-footer">
                        <span>Already have an account?</span>
                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/login">Login</a>
                    </div>
                </section>
            </div>
        </main>

        <footer class="auth-bottom-bar">
            <div class="auth-bottom-inner">
                <span>&copy; 2026 FINORA. All rights reserved.</span>
                <span>Standard User Registration</span>
            </div>
        </footer>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
</body>
</html>
