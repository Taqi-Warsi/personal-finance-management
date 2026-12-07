<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.Feedback" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.util.List" %>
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
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Feedback - Personal Finance Management Platform</title>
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
                        <h1 class="page-title">Feedback &amp; Support</h1>
                        <p class="page-subtitle">Submit platform feedback and track review status.</p>
                    </div>
                </div>
                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/advice">Advisor Advice</a>
            </header>
            <main id="main-content" tabindex="-1" class="content-wrap">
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

                <section class="card" aria-labelledby="submit-feedback-heading">
                    <div class="card-header">
                        <h2 id="submit-feedback-heading" class="card-title">Submit Feedback</h2>
                        <span class="badge badge-neutral">Max 2000 chars</span>
                    </div>
                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/feedback" class="form-grid" data-disable-on-submit="true">
                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                        <div class="form-group full" style="grid-column: 1 / -1;">
                            <label for="message">Message</label>
                            <textarea id="message" name="message" rows="4" maxlength="2000" required
                                      placeholder="Share suggestions, issues, or feature requests..."><%= HtmlEscaper.escape(formMessage) %></textarea>
                        </div>
                        <div class="form-actions full" style="grid-column: 1 / -1;">
                            <button type="submit" class="btn btn-primary">Submit Feedback</button>
                        </div>
                    </form>
                </section>

                <section class="card" aria-labelledby="feedback-history-heading">
                    <div class="card-header">
                        <h2 id="feedback-history-heading" class="card-title">Submission History</h2>
                        <span class="badge badge-neutral"><%= feedbackCount %></span>
                    </div>
                    <% if (feedbackList == null || feedbackList.isEmpty()) { %>
                        <div class="empty-state">
                            <strong>No feedback submitted yet</strong>
                            <span>Use the form above to send feedback to the platform administrators.</span>
                        </div>
                    <% } else { %>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                    <tr>
                                        <th>ID</th>
                                        <th>Message</th>
                                        <th>Status</th>
                                        <th>Submitted At</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% for (Feedback fb : feedbackList) {
                                        String status = fb.getStatus() != null ? fb.getStatus() : "";
                                        String badgeClass = "RESOLVED".equals(status) ? "badge-success"
                                                : ("IN_PROGRESS".equals(status) ? "badge-warning" : "badge-info");
                                    %>
                                        <tr>
                                            <td class="num">#<%= fb.getId() %></td>
                                            <td><%= HtmlEscaper.escape(fb.getMessage()) %></td>
                                            <td><span class="badge <%= badgeClass %>"><%= HtmlEscaper.escape(status) %></span></td>
                                            <td class="num"><%= HtmlEscaper.escape(fb.getCreatedAt() != null ? fb.getCreatedAt().toString() : "") %></td>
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
