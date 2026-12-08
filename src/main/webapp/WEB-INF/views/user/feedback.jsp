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
    String formMessage = (String) request.getAttribute("formMessage");

    @SuppressWarnings("unchecked")
    List<Feedback> feedbackList = (List<Feedback>) request.getAttribute("feedbackList");
    int feedbackCount = feedbackList != null ? feedbackList.size() : 0;
    int openCount = 0;
    int resolvedCount = 0;
    if (feedbackList != null) {
        for (Feedback fb : feedbackList) {
            if ("OPEN".equals(fb.getStatus())) openCount++;
            else if ("RESOLVED".equals(fb.getStatus())) resolvedCount++;
        }
    }

    String activeNav = "feedback";
    String navRole = "USER";
    AppUser actor = (AppUser) request.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
    String actorName = actor != null && actor.getName() != null ? actor.getName() : "User";
    String actorEmail = actor != null && actor.getEmail() != null ? actor.getEmail() : "";
    String actorInitials = !actorName.isBlank() ? actorName.trim().substring(0, 1).toUpperCase(Locale.ROOT) : "U";
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Platform Feedback — FINORA</title>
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
                        <div class="topbar-crumb">FINORA / USER / <strong>FEEDBACK</strong></div>
                        <h1 class="topbar-title">Feedback</h1>
                    </div>
                </div>
                <div class="topbar-right">
                    <span class="badge">ROLE: USER</span>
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
                        <h2 class="workspace-title">Platform Feedback</h2>
                        <p class="workspace-subtitle">Submit platform feedback or ledger support notes to FINORA administrators and track the status of your previous submissions.</p>
                    </div>
                    <div class="form-actions">
                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/advice">Advisor Advice &rarr;</a>
                    </div>
                </div>

                <% if (successMessage != null && !successMessage.isBlank()) { %>
                    <p class="alert alert-success" role="status"><%= HtmlEscaper.escape(successMessage) %></p>
                <% } %>
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <section class="kpi-grid" aria-label="Feedback Summary">
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Submitted</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value"><%= feedbackCount %></div>
                        <div class="kpi-meta">Total feedback tickets</div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Open</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value"><%= openCount %></div>
                        <div class="kpi-meta">Awaiting review</div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Resolved</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value accent"><%= resolvedCount %></div>
                        <div class="kpi-meta">Completed tickets</div>
                    </div>
                </section>

                <div class="split-form-history">
                    <section class="card" aria-labelledby="submit-feedback-heading">
                        <div class="card-header">
                            <div>
                                <h3 id="submit-feedback-heading" class="card-title">Submit Feedback</h3>
                                <p class="page-subtitle">Describe your question, request, or observation below.</p>
                            </div>
                            <span class="badge badge-neutral">Max 2000</span>
                        </div>
                        <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/feedback" class="auth-form" data-disable-on-submit="true">
                            <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                            <div class="form-group">
                                <label for="message">Message</label>
                                <textarea id="message" name="message" rows="5" maxlength="2000" required
                                          placeholder="Provide details for the administrator..."><%= HtmlEscaper.escape(formMessage) %></textarea>
                            </div>
                            <button type="submit" class="btn btn-primary" style="width: 100%;">Submit Feedback &rarr;</button>
                        </form>
                    </section>

                    <section class="card" aria-labelledby="feedback-history-heading">
                        <div class="card-header">
                            <div>
                                <h3 id="feedback-history-heading" class="card-title">Feedback History</h3>
                                <p class="page-subtitle">Previously submitted items and their current review status.</p>
                            </div>
                            <span class="badge badge-neutral"><%= feedbackCount %></span>
                        </div>
                        <% if (feedbackList == null || feedbackList.isEmpty()) { %>
                            <div class="empty-state">
                                <strong>No feedback submitted yet</strong>
                                <span>Use the form to send feedback to the platform administrators.</span>
                            </div>
                        <% } else { %>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                        <tr>
                                            <th>ID</th>
                                            <th>Date</th>
                                            <th>Message</th>
                                            <th>Status</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <% for (Feedback fb : feedbackList) {
                                            String status = fb.getStatus() != null ? fb.getStatus() : "";
                                            String badgeClass = "RESOLVED".equals(status) ? "badge-neutral"
                                                    : ("IN_PROGRESS".equals(status) ? "badge-warning" : "badge-danger");
                                        %>
                                            <tr>
                                                <td class="num" style="text-align: left;">#<%= fb.getId() %></td>
                                                <td class="num" style="text-align: left; white-space: nowrap;"><%= HtmlEscaper.escape(fb.getCreatedAt() != null ? fb.getCreatedAt().toString() : "") %></td>
                                                <td><%= HtmlEscaper.escape(fb.getMessage()) %></td>
                                                <td><span class="badge <%= badgeClass %>"><%= HtmlEscaper.escape(status) %></span></td>
                                            </tr>
                                        <% } %>
                                    </tbody>
                                </table>
                            </div>
                        <% } %>
                    </section>
                </div>
            </main>
        </div>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
</body>
</html>
