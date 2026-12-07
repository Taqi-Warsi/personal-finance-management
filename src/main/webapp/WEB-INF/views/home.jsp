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
    <%@ include file="/WEB-INF/views/includes/styles.jspf" %>
</head>
<body>
<% if (currentUserName != null) {
    String activeNav = "home";
    String navRole = currentUserRole != null ? currentUserRole : "";
%>
    <div class="app-shell">
        <%@ include file="/WEB-INF/views/includes/sidebar.jspf" %>
        <div class="main-area">
            <header class="topbar">
                <div class="topbar-left">
                    <button id="mobileMenuBtn" type="button" class="mobile-menu-btn" aria-label="Open navigation" aria-expanded="false" onclick="toggleSidebar()">
                        <svg class="icon-lg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
                    </button>
                    <div>
                        <h1 class="page-title">Workspace Overview</h1>
                        <p class="page-subtitle">Welcome back, <strong><%= HtmlEscaper.escape(currentUserName) %></strong></p>
                    </div>
                </div>
                <span class="badge badge-success"><%= HtmlEscaper.escape(currentUserRole) %></span>
            </header>
            <main id="main-content" tabindex="-1" class="content-wrap">
                <% if ("USER".equals(currentUserRole)) { %>
                    <section class="kpi-grid" aria-label="Personal finance modules">
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Expenses</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M2 5h20v14H2z"/><path d="M2 10h20"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Expense Ledger</div>
                                <p class="kpi-meta">Record daily spending in &#8377;, filter by date range, and keep budgets in sync.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 14px;">
                                <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Manage Expenses</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Budgets</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2v20M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Monthly Limits</div>
                                <p class="kpi-meta">Configure category limits per month and monitor real-time utilization.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 14px;">
                                <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Manage Budgets</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Goals</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value accent" style="font-size: 19px;">Savings Targets</div>
                                <p class="kpi-meta">Set savings milestones, add contributions, and track completion.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 14px;">
                                <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/goals">Manage Goals</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Reports</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M3 3v18h18"/><path d="M18 17V9"/><path d="M13 17V5"/><path d="M8 17v-3"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Financial Reports</div>
                                <p class="kpi-meta">Inspect category breakdowns, monthly trends, and goal summaries.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 14px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/reports">View Reports</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Advisory</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Advisor Advice</div>
                                <p class="kpi-meta">Review financial recommendations tailored to your account by advisors.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 14px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/advice">View Advice</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Support</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Feedback</div>
                                <p class="kpi-meta">Submit platform feedback and track review status from administrators.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 14px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/feedback">Submit Feedback</a>
                            </div>
                        </div>
                    </section>
                <% } else if ("ADVISOR".equals(currentUserRole)) { %>
                    <section class="card">
                        <div class="card-header">
                            <h2 class="card-title">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                                Financial Advisor Workspace
                            </h2>
                            <span class="badge badge-info">ADVISOR</span>
                        </div>
                        <p class="page-subtitle">Publish financial advice, update existing recommendations, and review user interaction threads.</p>
                        <div class="form-actions" style="margin-top: 16px;">
                            <a class="btn btn-primary" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice">Open Advisor Console</a>
                        </div>
                    </section>
                <% } else if ("ADMIN".equals(currentUserRole)) { %>
                    <section class="card">
                        <div class="card-header">
                            <h2 class="card-title">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                                Platform Administration
                            </h2>
                            <span class="badge badge-info">ADMIN</span>
                        </div>
                        <p class="page-subtitle">Triage user feedback by status and provision new USER or ADVISOR accounts.</p>
                        <div class="form-actions" style="margin-top: 16px;">
                            <a class="btn btn-primary" href="<%= HtmlEscaper.escape(ctx) %>/admin/dashboard">Open Admin Dashboard</a>
                        </div>
                    </section>
                <% } %>

                <section class="card" aria-label="Session security status">
                    <div class="card-header" style="margin-bottom: 8px;">
                        <h2 class="card-title">Session &amp; Security</h2>
                        <span class="badge badge-success">Active</span>
                    </div>
                    <p class="page-subtitle">Authenticated via PBKDF2-SHA256 with HttpOnly session cookies, CSRF token validation, and role-based route protection.</p>
                </section>
            </main>
        </div>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
<% } else { %>
    <a href="#main-content" class="skip-link">Skip to main content</a>
    <div class="public-shell">
        <header class="public-header">
            <div class="sidebar-brand" style="padding: 0; border-bottom: none;">
                <span class="brand-mark" aria-hidden="true">PF</span>
                <div>
                    <div class="brand-title">FinTrack Pro</div>
                    <div class="brand-sub">Personal Finance Platform</div>
                </div>
            </div>
            <nav class="public-nav" aria-label="Account navigation">
                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/login">Login</a>
                <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/register">Register</a>
            </nav>
        </header>
        <main id="main-content" tabindex="-1" class="hero-wrap">
            <section class="hero-banner">
                <span class="hero-eyebrow">Personal Finance SaaS</span>
                <h1>Take control of every rupee with precision budgeting and goal tracking.</h1>
                <p>Manage daily expenses, enforce transaction-safe monthly category budgets, track savings goals, and collaborate with financial advisors in one unified workspace.</p>
                <div class="form-actions">
                    <a class="btn btn-primary" href="<%= HtmlEscaper.escape(ctx) %>/register">Create Free Account</a>
                    <a class="btn btn-secondary" href="<%= HtmlEscaper.escape(ctx) %>/login">Sign in to Workspace</a>
                </div>
            </section>
            <section class="kpi-grid" aria-label="Platform capabilities">
                <div class="kpi-card">
                    <div class="kpi-top">
                        <span class="kpi-label">Expenses &amp; Budgets</span>
                        <span class="kpi-icon" aria-hidden="true">
                            <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2v20M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>
                        </span>
                    </div>
                    <div class="kpi-value" style="font-size: 19px;">Atomic Budget Sync</div>
                    <p class="kpi-meta">Every expense mutation updates matching monthly budget totals inside a single MySQL transaction.</p>
                </div>
                <div class="kpi-card">
                    <div class="kpi-top">
                        <span class="kpi-label">Savings Goals</span>
                        <span class="kpi-icon" aria-hidden="true">
                            <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/></svg>
                        </span>
                    </div>
                    <div class="kpi-value accent" style="font-size: 19px;">Goal Progress</div>
                    <p class="kpi-meta">Define targets, log incremental savings contributions, and automatically track completion status.</p>
                </div>
                <div class="kpi-card">
                    <div class="kpi-top">
                        <span class="kpi-label">Security &amp; Roles</span>
                        <span class="kpi-icon" aria-hidden="true">
                            <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                        </span>
                    </div>
                    <div class="kpi-value" style="font-size: 19px;">Role-Based Access</div>
                    <p class="kpi-meta">Dedicated workflows for USER, ADVISOR, and ADMIN protected by PBKDF2 hashing and CSRF tokens.</p>
                </div>
            </section>
        </main>
        <footer class="site-footer">
            <span>Online Personal Finance Management Platform &middot; Java 17 &middot; Jakarta Servlet 6 &middot; MySQL</span>
            <span><a href="<%= HtmlEscaper.escape(ctx) %>/health">System Health</a> &middot; <a href="<%= HtmlEscaper.escape(ctx) %>/login">Login</a></span>
        </footer>
    </div>
<% } %>
</body>
</html>
