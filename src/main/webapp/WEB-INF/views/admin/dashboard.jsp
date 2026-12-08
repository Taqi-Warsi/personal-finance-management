<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.AppUser" %>
<%@ page import="com.pfm.model.Feedback" %>
<%@ page import="com.pfm.web.filter.AuthenticationFilter" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Locale" %>
<%
    String ctx = request.getContextPath();
    String csrfToken = (String) request.getAttribute("csrfToken");
    String successMessage = (String) request.getAttribute("successMessage");
    String errorMessage = (String) request.getAttribute("errorMessage");
    String filterStatus = (String) request.getAttribute("filterStatus");

    String formName = (String) request.getAttribute("formName");
    String formEmail = (String) request.getAttribute("formEmail");
    String formRole = (String) request.getAttribute("formRole");

    @SuppressWarnings("unchecked")
    List<Feedback> feedbackList = (List<Feedback>) request.getAttribute("feedbackList");

    int totalFeedback = feedbackList != null ? feedbackList.size() : 0;
    int openCount = 0;
    int resolvedCount = 0;
    if (feedbackList != null) {
        for (Feedback fb : feedbackList) {
            if ("OPEN".equals(fb.getStatus())) openCount++;
            else if ("RESOLVED".equals(fb.getStatus())) resolvedCount++;
        }
    }

    String activeNav = "admin";
    String navRole = "ADMIN";
    AppUser actor = (AppUser) request.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
    String actorName = actor != null && actor.getName() != null ? actor.getName() : "Admin";
    String actorEmail = actor != null && actor.getEmail() != null ? actor.getEmail() : "";
    String actorInitials = !actorName.isBlank() ? actorName.trim().substring(0, 1).toUpperCase(Locale.ROOT) : "AD";
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Admin Console — FINORA</title>
    <%@ include file="/WEB-INF/views/includes/styles.jspf" %>
</head>
<body>
    <div class="app-shell">
        <%@ include file="/WEB-INF/views/includes/sidebar.jspf" %>
        <div class="main-area">
            <header class="topbar">
                <div class="topbar-left">
                    <button id="mobileMenuBtn" type="button" class="mobile-menu-btn" aria-label="Open navigation" aria-expanded="false" onclick="toggleSidebar()">
                        <svg class="icon-lg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
                    </button>
                    <div>
                        <div class="topbar-crumb">FINORA / ADMIN / <strong>CONSOLE</strong></div>
                        <h1 class="topbar-title">Admin Console</h1>
                    </div>
                </div>
                <div class="topbar-right">
                    <span class="badge">ROLE: ADMIN</span>
                    <div class="topbar-user">
                        <span class="user-avatar" aria-hidden="true"><%= HtmlEscaper.escape(actorInitials) %></span>
                        <div>
                            <div class="user-meta-name"><%= HtmlEscaper.escape(actorName) %></div>
                            <% if (!actorEmail.isBlank()) { %>
                                <div class="user-meta-email"><%= HtmlEscaper.escape(actorEmail) %></div>
                            <% } %>
                        </div>
                    </div>
                </div>
            </header>

            <main id="main-content" tabindex="-1" class="content-wrap">
                <div class="workspace-header">
                    <div>
                        <h2 class="workspace-title">Platform Administration</h2>
                        <p class="workspace-subtitle">Provision USER and ADVISOR accounts internally and triage user feedback tickets.</p>
                    </div>
                    <div class="form-actions">
                        <a class="btn btn-secondary btn-sm" href="#accounts-section">Account Management</a>
                        <a class="btn btn-secondary btn-sm" href="#feedback-section">Feedback Management</a>
                    </div>
                </div>

                <% if (successMessage != null && !successMessage.isBlank()) { %>
                    <p class="alert alert-success" role="status"><%= HtmlEscaper.escape(successMessage) %></p>
                <% } %>
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <section class="kpi-grid" aria-label="Feedback summary">
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Displayed Feedback</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value"><%= totalFeedback %></div>
                        <div class="kpi-meta"><%= (filterStatus != null && !filterStatus.isBlank()) ? "Filtered: " + HtmlEscaper.escape(filterStatus) : "All statuses" %></div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Open Items</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value"><%= openCount %></div>
                        <div class="kpi-meta">Awaiting triage or action</div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Resolved Items</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value accent"><%= resolvedCount %></div>
                        <div class="kpi-meta">Completed in current view</div>
                    </div>
                </section>

                <section id="accounts-section" class="card" aria-labelledby="create-account-heading">
                    <div class="card-header">
                        <div>
                            <h3 id="create-account-heading" class="card-title">Provision Account</h3>
                            <p class="page-subtitle">Advisor and User accounts can be provisioned internally here.</p>
                        </div>
                        <span class="badge badge-neutral">USER / ADVISOR</span>
                    </div>
                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/admin/dashboard" class="form-grid" data-disable-on-submit="true">
                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                        <input type="hidden" name="action" value="createAccount">
                        <div class="form-group">
                            <label for="name">Full Name</label>
                            <input id="name" name="name" type="text" maxlength="100" required
                                   placeholder="e.g. Clara Lin" value="<%= HtmlEscaper.escape(formName) %>">
                        </div>
                        <div class="form-group">
                            <label for="email">Email Address</label>
                            <input id="email" name="email" type="email" maxlength="150" required
                                   placeholder="clara.lin@finora.app" value="<%= HtmlEscaper.escape(formEmail) %>">
                        </div>
                        <div class="form-group">
                            <label for="role">Assigned Role</label>
                            <select id="role" name="role" required>
                                <option value="ADVISOR"<%= "ADVISOR".equals(formRole) ? " selected" : "" %>>ADVISOR</option>
                                <option value="USER"<%= "USER".equals(formRole) ? " selected" : "" %>>USER</option>
                            </select>
                            <span class="field-hint">Admin provisioning supports USER or ADVISOR roles.</span>
                        </div>
                        <div class="form-group">
                            <label for="password">Initial Password</label>
                            <div class="password-wrap">
                                <input id="password" name="password" type="password" minlength="8" required
                                       placeholder="Minimum 8 characters">
                                <button type="button" class="password-toggle" aria-label="Show password" aria-pressed="false" onclick="togglePassword('password', this)">
                                    <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                </button>
                            </div>
                        </div>
                        <div class="form-actions full" style="grid-column: 1 / -1;">
                            <button type="submit" class="btn btn-primary">Provision Account &rarr;</button>
                        </div>
                    </form>
                </section>

                <section id="feedback-section" class="card" aria-labelledby="feedback-list-heading">
                    <div class="card-header" style="flex-wrap: wrap;">
                        <div>
                            <h3 id="feedback-list-heading" class="card-title">Feedback Records</h3>
                            <p class="page-subtitle">Review user-submitted feedback and update status across OPEN, IN_PROGRESS, and RESOLVED.</p>
                        </div>
                        <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/admin/dashboard" class="inline-form" aria-label="Filter Feedback">
                            <label for="filterStatus" style="font-size: 12px; color: var(--text-muted);">Status</label>
                            <select id="filterStatus" name="status" style="width: auto; min-height: 30px; padding: 4px 10px; font-size: 13px;">
                                <option value="">All</option>
                                <option value="OPEN"<%= "OPEN".equals(filterStatus) ? " selected" : "" %>>OPEN</option>
                                <option value="IN_PROGRESS"<%= "IN_PROGRESS".equals(filterStatus) ? " selected" : "" %>>IN_PROGRESS</option>
                                <option value="RESOLVED"<%= "RESOLVED".equals(filterStatus) ? " selected" : "" %>>RESOLVED</option>
                            </select>
                            <button type="submit" class="btn btn-secondary btn-sm">Filter</button>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/admin/dashboard">Clear</a>
                        </form>
                    </div>
                    <% if (feedbackList == null || feedbackList.isEmpty()) { %>
                        <div class="empty-state">
                            <strong>No feedback records found</strong>
                            <span>User feedback matching your filter will appear here.</span>
                        </div>
                    <% } else { %>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                    <tr>
                                        <th>ID</th>
                                        <th>User</th>
                                        <th>Message</th>
                                        <th>Status</th>
                                        <th>Created At</th>
                                        <th>Update Status</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% for (Feedback fb : feedbackList) {
                                        String curStatus = fb.getStatus() != null ? fb.getStatus() : "";
                                        String badgeClass = "RESOLVED".equals(curStatus) ? "badge-neutral"
                                                : ("IN_PROGRESS".equals(curStatus) ? "badge-warning" : "badge-danger");
                                    %>
                                        <tr>
                                            <td class="num" style="text-align: left;">#<%= fb.getId() %></td>
                                            <td><span class="badge badge-neutral">User #<%= fb.getUserId() %></span></td>
                                            <td><%= HtmlEscaper.escape(fb.getMessage()) %></td>
                                            <td><span class="badge <%= badgeClass %>"><%= HtmlEscaper.escape(curStatus) %></span></td>
                                            <td class="num" style="text-align: left; white-space: nowrap;"><%= HtmlEscaper.escape(fb.getCreatedAt() != null ? fb.getCreatedAt().toString() : "") %></td>
                                            <td>
                                                <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/admin/dashboard" class="inline-form">
                                                    <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                                                    <input type="hidden" name="action" value="updateFeedbackStatus">
                                                    <input type="hidden" name="feedbackId" value="<%= fb.getId() %>">
                                                    <select name="status" aria-label="Status for feedback <%= fb.getId() %>" style="width: auto; min-height: 30px; padding: 4px 8px; font-size: 12px;">
                                                        <option value="OPEN"<%= "OPEN".equals(curStatus) ? " selected" : "" %>>OPEN</option>
                                                        <option value="IN_PROGRESS"<%= "IN_PROGRESS".equals(curStatus) ? " selected" : "" %>>IN_PROGRESS</option>
                                                        <option value="RESOLVED"<%= "RESOLVED".equals(curStatus) ? " selected" : "" %>>RESOLVED</option>
                                                    </select>
                                                    <button type="submit" class="btn btn-primary btn-sm">Update</button>
                                                </form>
                                            </td>
                                        </tr>
                                    <% } %>
                                </tbody>
                            </table>
                        </div>
                    <% } %>
                </section>
            </main>
        </div>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
</body>
</html>
