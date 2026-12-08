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
    <title>FINORA — Your Money. Your Direction.</title>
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
                    <% if ("USER".equals(currentUserRole)) { %>
                        <div>
                            <div class="topbar-crumb">FINORA / USER / <strong>OVERVIEW</strong></div>
                            <h1 class="topbar-title">User Overview Dashboard</h1>
                        </div>
                    <% } else if ("ADVISOR".equals(currentUserRole)) { %>
                        <div>
                            <div class="topbar-crumb">FINORA / ADVISOR / <strong>OVERVIEW</strong></div>
                            <h1 class="topbar-title">Advisor Overview</h1>
                        </div>
                    <% } else if ("ADMIN".equals(currentUserRole)) { %>
                        <div>
                            <div class="topbar-crumb">FINORA / ADMIN / <strong>OVERVIEW</strong></div>
                            <h1 class="topbar-title">Admin Overview</h1>
                        </div>
                    <% } else { %>
                        <div>
                            <h1 class="page-title">Workspace Overview</h1>
                            <p class="page-subtitle">Welcome back, <strong><%= HtmlEscaper.escape(currentUserName) %></strong></p>
                        </div>
                    <% } %>
                </div>
                <% if ("USER".equals(currentUserRole) || "ADVISOR".equals(currentUserRole) || "ADMIN".equals(currentUserRole)) {
                    String initials = currentUserName != null && !currentUserName.isBlank()
                            ? currentUserName.trim().substring(0, 1).toUpperCase(java.util.Locale.ROOT)
                            : ("ADMIN".equals(currentUserRole) ? "AD" : ("ADVISOR".equals(currentUserRole) ? "A" : "U"));
                    String workspaceLabel = "ADMIN".equals(currentUserRole) ? "Admin Workspace"
                            : ("ADVISOR".equals(currentUserRole) ? "Advisor Workspace" : "Personal Workspace");
                %>
                    <div class="topbar-right">
                        <span class="badge">ROLE: <%= HtmlEscaper.escape(currentUserRole) %></span>
                        <div class="topbar-user">
                            <span class="user-avatar" aria-hidden="true"><%= HtmlEscaper.escape(initials) %></span>
                            <div>
                                <div class="user-meta-name"><%= HtmlEscaper.escape(currentUserName) %></div>
                                <div class="user-meta-email"><%= workspaceLabel %></div>
                            </div>
                        </div>
                    </div>
                <% } else { %>
                    <span class="badge badge-success"><%= HtmlEscaper.escape(currentUserRole) %></span>
                <% } %>
            </header>
            <main id="main-content" tabindex="-1" class="content-wrap">
                <% if ("USER".equals(currentUserRole)) { %>
                    <div class="workspace-header">
                        <div>
                            <h2 class="workspace-title">Financial Overview</h2>
                            <p class="workspace-subtitle">Access your recorded expenses, monthly budget ceilings, savings goals, and financial reports.</p>
                        </div>
                        <div class="form-actions">
                            <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">+ Add Expense</a>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Create Budget</a>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/goals">Create Goal</a>
                        </div>
                    </div>
                    <section class="kpi-grid" aria-label="Personal finance modules">
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Ledger // Expenses</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M2 5h20v14H2z"/><path d="M2 10h20"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Expense Ledger</div>
                                <p class="kpi-meta">Record daily spending in &#8377;, filter by date range, and keep budgets in sync.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Manage Expenses &rarr;</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Allocation // Budgets</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2v20M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Monthly Limits</div>
                                <p class="kpi-meta">Configure category ceilings per month and monitor real-time utilization.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Manage Budgets &rarr;</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Milestones // Goals</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value accent" style="font-size: 19px;">Savings Targets</div>
                                <p class="kpi-meta">Set savings milestones, log incremental contributions, and track completion.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/goals">Manage Goals &rarr;</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Statement // Reports</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M3 3v18h18"/><path d="M18 17V9"/><path d="M13 17V5"/><path d="M8 17v-3"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Monthly Reports</div>
                                <p class="kpi-meta">Inspect category breakdowns, monthly trends, and goal summaries.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/reports">View Reports &rarr;</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Guidance // Advisory</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Advisor Advice</div>
                                <p class="kpi-meta">Review financial recommendations tailored to your account by advisors.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/advice">View Advice &rarr;</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Support // Feedback</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Platform Feedback</div>
                                <p class="kpi-meta">Submit platform feedback and track review status from administrators.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/feedback">Submit Feedback &rarr;</a>
                            </div>
                        </div>
                    </section>
                <% } else if ("ADVISOR".equals(currentUserRole)) { %>
                    <div class="workspace-header">
                        <div>
                            <h2 class="workspace-title">Advisor Overview</h2>
                            <p class="workspace-subtitle">Publish structured financial recommendations and manage client interaction threads.</p>
                        </div>
                        <div class="form-actions">
                            <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice#advice-section">Manage Advice</a>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice#interactions-section">View Interactions</a>
                        </div>
                    </div>
                    <section class="kpi-grid" aria-label="Advisor workspace modules">
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Advisory // Recommendations</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Advice Management</div>
                                <p class="kpi-meta">Draft, publish, update, and remove financial recommendations for user accounts.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice#advice-section">Open Advice Console &rarr;</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Advisory // Threads</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Advisor Interactions</div>
                                <p class="kpi-meta">Send direct messages to users and inspect chronological conversation history.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice#interactions-section">View Interactions &rarr;</a>
                            </div>
                        </div>
                    </section>
                <% } else if ("ADMIN".equals(currentUserRole)) { %>
                    <div class="workspace-header">
                        <div>
                            <h2 class="workspace-title">Admin Overview</h2>
                            <p class="workspace-subtitle">Provision USER and ADVISOR accounts and triage platform feedback tickets.</p>
                        </div>
                        <div class="form-actions">
                            <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/admin/dashboard#accounts-section">Manage Accounts</a>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/admin/dashboard#feedback-section">Review Feedback</a>
                        </div>
                    </div>
                    <section class="kpi-grid" aria-label="Admin workspace modules">
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Administration // Accounts</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><line x1="19" y1="8" x2="19" y2="14"/><line x1="22" y1="11" x2="16" y2="11"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Account Management</div>
                                <p class="kpi-meta">Provision new USER and ADVISOR accounts internally with PBKDF2-hashed credentials.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/admin/dashboard#accounts-section">Open Account Provisioning &rarr;</a>
                            </div>
                        </div>
                        <div class="kpi-card">
                            <div>
                                <div class="kpi-top">
                                    <span class="kpi-label">Administration // Triage</span>
                                    <span class="kpi-icon" aria-hidden="true">
                                        <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                                    </span>
                                </div>
                                <div class="kpi-value" style="font-size: 19px;">Feedback Management</div>
                                <p class="kpi-meta">Filter user-submitted feedback by status and update tickets across OPEN, IN_PROGRESS, and RESOLVED.</p>
                            </div>
                            <div class="form-actions" style="margin-top: 16px;">
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/admin/dashboard#feedback-section">Open Feedback Queue &rarr;</a>
                            </div>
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
    <div id="top" class="public-shell">
        <header class="public-header">
            <div class="public-header-inner">
                <a href="<%= HtmlEscaper.escape(ctx) %>/" class="finora-brand">
                    <span class="brand-square" aria-hidden="true">F</span>
                    <span class="brand-wordmark">FINORA</span>
                </a>
                <nav class="public-links" aria-label="Landing sections">
                    <a href="#features">Features</a>
                    <a href="#how-it-works">How It Works</a>
                    <a href="#security">Security</a>
                </nav>
                <nav class="public-nav" aria-label="Account navigation">
                    <a class="public-login-link" href="<%= HtmlEscaper.escape(ctx) %>/login">Login</a>
                    <a class="btn btn-primary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/register">Get Started</a>
                </nav>
            </div>
        </header>

        <main id="main-content" tabindex="-1" class="landing-main">
            <section class="landing-hero">
                <div class="landing-container">
                    <div class="hero-grid">
                        <div class="hero-copy">
                            <div class="eyebrow"><span class="eyebrow-dot" aria-hidden="true"></span></div>
                            <h1 class="hero-title">Your Money.<br>Your<br>Direction.</h1>
                            <p class="hero-subtitle">A smarter way to track, manage, and grow your financial future.</p>
                            <div class="hero-actions">
                                <a class="btn btn-primary" href="<%= HtmlEscaper.escape(ctx) %>/register">Get Started &rarr;</a>
                                <a class="btn btn-secondary" href="#features">Explore Features</a>
                            </div>
                        </div>
                        <div class="hero-visual-frame" aria-hidden="true">
                            <svg class="hero-visual-svg" viewBox="0 0 560 420" fill="none" xmlns="http://www.w3.org/2000/svg">
                                <defs>
                                    <linearGradient id="bgGlow" x1="0" y1="0" x2="560" y2="420" gradientUnits="userSpaceOnUse">
                                        <stop offset="0%" stop-color="#121212"/>
                                        <stop offset="65%" stop-color="#080808"/>
                                        <stop offset="100%" stop-color="#1A0606"/>
                                    </linearGradient>
                                    <linearGradient id="barSilver" x1="0" y1="0" x2="1" y2="0">
                                        <stop offset="0%" stop-color="#E5E4E2"/>
                                        <stop offset="55%" stop-color="#9E9C9B"/>
                                        <stop offset="100%" stop-color="#4A4948"/>
                                    </linearGradient>
                                    <linearGradient id="barDark" x1="0" y1="0" x2="1" y2="0">
                                        <stop offset="0%" stop-color="#3A3A3A"/>
                                        <stop offset="60%" stop-color="#1D1D1D"/>
                                        <stop offset="100%" stop-color="#0E0E0E"/>
                                    </linearGradient>
                                    <linearGradient id="laserBeam" x1="0" y1="0" x2="1" y2="0">
                                        <stop offset="0%" stop-color="#D41514" stop-opacity="0.1"/>
                                        <stop offset="30%" stop-color="#FF2A29" stop-opacity="0.95"/>
                                        <stop offset="70%" stop-color="#D41514" stop-opacity="1"/>
                                        <stop offset="100%" stop-color="#D41514" stop-opacity="0.25"/>
                                    </linearGradient>
                                    <filter id="crimsonGlow" x="-20%" y="-80%" width="140%" height="260%">
                                        <feGaussianBlur stdDeviation="8" result="blur"/>
                                        <feMerge>
                                            <feMergeNode in="blur"/>
                                            <feMergeNode in="SourceGraphic"/>
                                        </feMerge>
                                    </filter>
                                </defs>
                                <rect width="560" height="420" fill="url(#bgGlow)"/>
                                <ellipse cx="280" cy="336" rx="220" ry="34" fill="#040404" opacity="0.85"/>
                                <rect x="92" y="250" width="44" height="82" fill="url(#barDark)" stroke="#2A2A2A" stroke-width="0.75"/>
                                <rect x="148" y="200" width="48" height="132" fill="url(#barDark)" stroke="#2F2F2F" stroke-width="0.75"/>
                                <rect x="208" y="138" width="50" height="194" fill="url(#barSilver)" stroke="#555555" stroke-width="0.75"/>
                                <rect x="268" y="86" width="54" height="246" fill="url(#barSilver)" stroke="#666666" stroke-width="0.75"/>
                                <rect x="332" y="170" width="48" height="162" fill="url(#barDark)" stroke="#333333" stroke-width="0.75"/>
                                <rect x="390" y="130" width="50" height="202" fill="url(#barSilver)" stroke="#525252" stroke-width="0.75"/>
                                <rect x="450" y="218" width="42" height="114" fill="url(#barDark)" stroke="#2A2A2A" stroke-width="0.75"/>
                                <line x1="20" y1="276" x2="545" y2="232" stroke="#D41514" stroke-width="10" opacity="0.22" filter="url(#crimsonGlow)"/>
                                <line x1="20" y1="276" x2="545" y2="232" stroke="url(#laserBeam)" stroke-width="2.5" filter="url(#crimsonGlow)"/>
                                <line x1="20" y1="276" x2="545" y2="232" stroke="#FF8A89" stroke-width="0.9" opacity="0.9"/>
                            </svg>
                        </div>
                    </div>
                </div>
            </section>

            <section id="features" class="landing-section">
                <div class="landing-container">
                    <div class="cap-layout">
                        <div>
                            <div class="eyebrow"><span class="eyebrow-dot" aria-hidden="true"></span> Core Capabilities</div>
                            <h2 class="section-serif-title">Four instruments for disciplined financial control.</h2>
                            <p class="section-muted-copy">Every record is stored in a structured relational ledger, giving you and your advisor an exact, auditable view of where your money moves each month.</p>
                        </div>
                        <div class="cap-grid">
                            <article class="cap-card">
                                <div>
                                    <div class="cap-card-top">
                                        <span class="cap-code">Ledger // Expenses</span>
                                        <span class="cap-icon" aria-hidden="true">
                                            <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M4 4h16v16H4z"/><path d="M4 9h16"/><path d="M9 14h6"/></svg>
                                        </span>
                                    </div>
                                    <h3>Expense Tracking</h3>
                                </div>
                                <p>Record daily transactions in &#8377; by category and date. Filter historical entries across months to inspect recurring obligations and discretionary spending.</p>
                            </article>
                            <article class="cap-card">
                                <div>
                                    <div class="cap-card-top">
                                        <span class="cap-code">Allocation // Budgets</span>
                                        <span class="cap-icon" aria-hidden="true">
                                            <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="3" y="5" width="18" height="14" rx="1"/><path d="M3 10h18"/></svg>
                                        </span>
                                    </div>
                                    <h3>Budget Management</h3>
                                </div>
                                <p>Assign explicit monthly ceilings per spending category. Monitor remaining allowances against logged expenses so adjustments happen before limits are exceeded.</p>
                            </article>
                            <article class="cap-card">
                                <div>
                                    <div class="cap-card-top">
                                        <span class="cap-code">Milestones // Goals</span>
                                        <span class="cap-icon" aria-hidden="true">
                                            <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M5 3v18"/><path d="M5 4h12l-2 4 2 4H5"/></svg>
                                        </span>
                                    </div>
                                    <h3>Financial Goals</h3>
                                </div>
                                <p>Establish concrete savings targets&mdash;from emergency reserves to major purchases&mdash;and track cumulative progress against target dates.</p>
                            </article>
                            <article class="cap-card">
                                <div>
                                    <div class="cap-card-top">
                                        <span class="cap-code">Statement // Reports</span>
                                        <span class="cap-icon" aria-hidden="true">
                                            <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M3 3v18h18"/><path d="M8 17v-5"/><path d="M13 17V9"/><path d="M18 17V6"/></svg>
                                        </span>
                                    </div>
                                    <h3>Monthly Reports</h3>
                                </div>
                                <p>Review structured end-of-month statements summarizing category-level outflows, budget utilization, and goal progress across your selected reporting periods.</p>
                            </article>
                        </div>
                    </div>
                </div>
            </section>

            <section id="how-it-works" class="landing-section">
                <div class="landing-container">
                    <div class="eyebrow"><span class="eyebrow-dot" aria-hidden="true"></span> Platform Workflow</div>
                    <h2 class="section-serif-title">From registration to your<br>role-specific workspace.</h2>
                    <div class="workflow-grid">
                        <div class="workflow-step">
                            <div class="step-label">Step One</div>
                            <h3>Register an Account</h3>
                            <p>Select Get Started to open your personal finance profile. New accounts initialize a clean ledger ready for your expenses, budgets, and savings targets.</p>
                        </div>
                        <div class="workflow-step">
                            <div class="step-label">Step Two</div>
                            <h3>Authenticate by Role</h3>
                            <p>Returning users and financial advisors sign in via Login. Session authentication routes each user directly to their dedicated role-specific workspace.</p>
                        </div>
                        <div class="workflow-step">
                            <div class="step-label">Step Three</div>
                            <h3>Manage &amp; Close Session</h3>
                            <p>Update transactions, inspect monthly reports, and review advisor notes. Logging out terminates your server session and returns you cleanly to this public page.</p>
                        </div>
                    </div>
                </div>
            </section>

            <section class="landing-section">
                <div class="landing-container">
                    <div class="guidance-layout">
                        <div class="advisor-brief-card">
                            <div class="brief-header">
                                <div>
                                    <div class="cap-code">Advisor Brief // Sample Structure</div>
                                    <div class="brief-title">Allocation Review</div>
                                </div>
                                <span class="cap-icon" aria-hidden="true">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/></svg>
                                </span>
                            </div>
                            <div class="brief-box">
                                <div class="brief-box-top">
                                    <span class="cap-code">Observation</span>
                                    <span class="cap-code">Sample Brief</span>
                                </div>
                                <p>Discretionary dining expenses are trending above monthly budget ceiling while fixed housing costs remain steady.</p>
                            </div>
                            <div class="brief-box">
                                <div class="brief-box-top">
                                    <span class="cap-code">Recommended Action</span>
                                </div>
                                <p>Reallocate &#8377;2,400.00 from discretionary categories toward your Emergency Reserve goal to maintain your target completion date.</p>
                            </div>
                            <div class="brief-footer">
                                <span>Advisor Access</span>
                                <span>Read + Guidance</span>
                            </div>
                        </div>
                        <div>
                            <div class="eyebrow"><span class="eyebrow-dot" aria-hidden="true"></span> Financial Guidance</div>
                            <h2 class="section-serif-title">Direct advisor oversight grounded in your ledger.</h2>
                            <p class="section-muted-copy">Rather than relying on generic automated tips, FINORA connects you with a financial advisor through a dedicated role-based workflow.</p>
                            <ul class="guidance-bullets">
                                <li>
                                    <svg class="icon guidance-bullet-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75"><circle cx="12" cy="12" r="9"/><path d="M9 12l2 2 4-4"/></svg>
                                    <span>Advisors publish structured financial recommendations tailored to your spending, budgets, and goals.</span>
                                </li>
                                <li>
                                    <svg class="icon guidance-bullet-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75"><circle cx="12" cy="12" r="9"/><path d="M9 12l2 2 4-4"/></svg>
                                    <span>Receive guidance and category adjustment recommendations directly inside your workspace.</span>
                                </li>
                            </ul>
                        </div>
                    </div>
                </div>
            </section>

            <section id="security" class="landing-section">
                <div class="landing-container">
                    <div class="security-header">
                        <div>
                            <div class="eyebrow"><span class="eyebrow-dot" aria-hidden="true"></span> Security Architecture</div>
                            <h2 class="section-serif-title" style="margin-bottom: 0;">Authenticated sessions and protected financial records.</h2>
                        </div>
                        <p class="section-muted-copy">Built on a server-rendered Java Servlet and JSP architecture backed by MySQL, FINORA enforces strict access boundaries at every request.</p>
                    </div>
                    <div class="security-grid">
                        <article class="security-card">
                            <div class="security-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                            </div>
                            <h3>Protected Credentials</h3>
                            <p>User passwords are salted and hashed with PBKDF2-SHA256 prior to persistence so raw credentials are never stored in plain text.</p>
                        </article>
                        <article class="security-card">
                            <div class="security-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                            </div>
                            <h3>Session-Validated Routes</h3>
                            <p>Protected dashboard and ledger views verify an active HttpOnly session, CSRF token, and user role before rendering financial data.</p>
                        </article>
                        <article class="security-card">
                            <div class="security-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75"><ellipse cx="12" cy="5" rx="9" ry="3"/><path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5"/><path d="M3 12c0 1.66 4 3 9 3s9-1.34 9-3"/></svg>
                            </div>
                            <h3>Relational Data Integrity</h3>
                            <p>Parameterized JDBC queries and transactional budget updates keep user transactions, budgets, and reports isolated per account.</p>
                        </article>
                    </div>
                </div>
            </section>

            <section class="cta-band">
                <div class="landing-container">
                    <div class="cta-band-inner">
                        <div class="cta-band-copy">
                            <div class="eyebrow"><span class="eyebrow-dot" aria-hidden="true"></span> Begin Your Ledger</div>
                            <h2 class="section-serif-title">Establish clarity over your personal finances today.</h2>
                            <p class="section-muted-copy">Create an account to start recording expenses, budgets, and goals, or sign in to resume your existing session.</p>
                        </div>
                        <div class="hero-actions">
                            <a class="btn btn-primary" href="<%= HtmlEscaper.escape(ctx) %>/register">Create Account &rarr;</a>
                            <a class="btn btn-secondary" href="<%= HtmlEscaper.escape(ctx) %>/login">Login</a>
                        </div>
                    </div>
                </div>
            </section>
        </main>

        <footer class="landing-footer">
            <div class="landing-container">
                <div class="footer-grid">
                    <div>
                        <a href="<%= HtmlEscaper.escape(ctx) %>/" class="finora-brand">
                            <span class="brand-square" aria-hidden="true">F</span>
                            <span class="brand-wordmark">FINORA</span>
                        </a>
                        <p class="footer-brand-tagline">Your Money. Your Direction.</p>
                        <p class="footer-brand-desc">A smarter way to track, manage, and grow your financial future.</p>
                        <div class="footer-crimson-rule" aria-hidden="true"></div>
                    </div>
                    <div>
                        <h3 class="footer-col-title">Platform</h3>
                        <ul class="footer-col-links">
                            <li><a href="<%= HtmlEscaper.escape(ctx) %>/">Home</a></li>
                            <li><a href="#features">Features</a></li>
                            <li><a href="#how-it-works">How It Works</a></li>
                        </ul>
                    </div>
                    <div>
                        <h3 class="footer-col-title">Account</h3>
                        <ul class="footer-col-links">
                            <li><a href="<%= HtmlEscaper.escape(ctx) %>/login">Login</a></li>
                            <li><a class="footer-accent-link" href="<%= HtmlEscaper.escape(ctx) %>/register">Create Account</a></li>
                        </ul>
                    </div>
                    <div>
                        <h3 class="footer-col-title">Support</h3>
                        <ul class="footer-col-links">
                            <li><a href="#security">Security</a></li>
                            <li><a href="<%= HtmlEscaper.escape(ctx) %>/health">System Health</a></li>
                        </ul>
                    </div>
                </div>
                <div class="footer-bottom-bar">
                    <div class="footer-motto">
                        <span class="eyebrow-dot" aria-hidden="true"></span>
                        <span>Build better financial habits. Own your future.</span>
                    </div>
                    <a class="back-to-top" href="#top">Back to top &uarr;</a>
                </div>
                <div class="footer-copyright">&copy; 2026 FINORA. All rights reserved.</div>
            </div>
        </footer>
    </div>
<% } %>
</body>
</html>
