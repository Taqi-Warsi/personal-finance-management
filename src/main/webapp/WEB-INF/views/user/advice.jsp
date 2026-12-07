<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.Advice" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.util.List" %>
<%
    String ctx = request.getContextPath();
    String csrfToken = (String) request.getAttribute("csrfToken");
    String errorMessage = (String) request.getAttribute("errorMessage");

    @SuppressWarnings("unchecked")
    List<Advice> adviceList = (List<Advice>) request.getAttribute("adviceList");
    int adviceCount = adviceList != null ? adviceList.size() : 0;

    String activeNav = "advice";
    String navRole = "USER";
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Advisor Advice - Personal Finance Management Platform</title>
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
                        <h1 class="page-title">Advisor Advice</h1>
                        <p class="page-subtitle">Review financial recommendations provided by your advisors.</p>
                    </div>
                </div>
                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/reports">View Reports</a>
            </header>
            <main id="main-content" tabindex="-1" class="content-wrap">
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <section class="kpi-grid" aria-label="Advice Summary">
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Total Advice</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value"><%= adviceCount %></div>
                        <div class="kpi-meta">Recommendations addressed to your account</div>
                    </div>
                </section>

                <section class="card" aria-labelledby="advice-list-heading">
                    <div class="card-header">
                        <h2 id="advice-list-heading" class="card-title">Received Advice</h2>
                        <span class="badge badge-neutral"><%= adviceCount %></span>
                    </div>
                    <% if (adviceList == null || adviceList.isEmpty()) { %>
                        <div class="empty-state">
                            <strong>No advisor advice yet</strong>
                            <span>Recommendations published by financial advisors for your account will appear here.</span>
                        </div>
                    <% } else { %>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                    <tr>
                                        <th>ID</th>
                                        <th>Advisor</th>
                                        <th>Recommendation</th>
                                        <th>Date</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% for (Advice a : adviceList) { %>
                                        <tr>
                                            <td class="num">#<%= a.getId() %></td>
                                            <td><span class="badge badge-info">Advisor #<%= a.getAdvisorId() %></span></td>
                                            <td><%= HtmlEscaper.escape(a.getMessage()) %></td>
                                            <td class="num"><%= HtmlEscaper.escape(a.getCreatedAt() != null ? a.getCreatedAt().toString() : "") %></td>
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
