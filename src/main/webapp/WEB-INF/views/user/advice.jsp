<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.Advice" %>
<%@ page import="com.pfm.model.AppUser" %>
<%@ page import="com.pfm.web.filter.AuthenticationFilter" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Locale" %>
<%
    String ctx = request.getContextPath();
    String errorMessage = (String) request.getAttribute("errorMessage");

    @SuppressWarnings("unchecked")
    List<Advice> adviceList = (List<Advice>) request.getAttribute("adviceList");
    int adviceCount = adviceList != null ? adviceList.size() : 0;

    String activeNav = "advice";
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
    <title>Advisor Advice — FINORA</title>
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
                        <div class="topbar-crumb">FINORA / USER / <strong>ADVISOR ADVICE</strong></div>
                        <h1 class="topbar-title">Advisor Advice</h1>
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
                        <h2 class="workspace-title">Advisor Advice</h2>
                        <p class="workspace-subtitle">Financial recommendations and allocation notes issued by your FINORA financial advisor.</p>
                    </div>
                    <div class="form-actions">
                        <span class="badge badge-neutral"><%= adviceCount %> <%= adviceCount == 1 ? "Record" : "Records" %></span>
                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/reports">View Reports &rarr;</a>
                    </div>
                </div>

                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <% if (adviceList == null || adviceList.isEmpty()) { %>
                    <section class="card" aria-labelledby="advice-empty-heading">
                        <h3 id="advice-empty-heading" class="card-title" style="margin-bottom: 16px;">Received Advice</h3>
                        <div class="empty-state">
                            <strong>No advisor advice yet</strong>
                            <span>Recommendations published by financial advisors for your account will appear here.</span>
                        </div>
                    </section>
                <% } else { %>
                    <div class="split-master-detail">
                        <div class="master-list" role="tablist" aria-label="Advisor recommendations">
                            <% for (int i = 0; i < adviceList.size(); i++) {
                                Advice a = adviceList.get(i);
                                boolean isFirst = (i == 0);
                            %>
                                <button type="button"
                                        role="tab"
                                        aria-selected="<%= isFirst ? "true" : "false" %>"
                                        class="master-item<%= isFirst ? " active" : "" %>"
                                        data-advice-target="adv-<%= a.getId() %>"
                                        onclick="selectAdviceItem(this)">
                                    <div class="master-item-meta">
                                        <span><%= HtmlEscaper.escape(a.getCreatedAt() != null ? a.getCreatedAt().toString() : "Record") %></span>
                                        <span>REF #<%= a.getId() %></span>
                                    </div>
                                    <div class="master-item-preview"><%= HtmlEscaper.escape(a.getMessage()) %></div>
                                    <div style="margin-top: 8px; font-size: 12px; color: var(--text-muted);">
                                        Advisor #<%= a.getAdvisorId() %>
                                    </div>
                                </button>
                            <% } %>
                        </div>

                        <div>
                            <% for (int i = 0; i < adviceList.size(); i++) {
                                Advice a = adviceList.get(i);
                                boolean isFirst = (i == 0);
                            %>
                                <article class="detail-panel"
                                         role="tabpanel"
                                         data-advice-panel="adv-<%= a.getId() %>"
                                         <%= isFirst ? "" : "hidden" %>>
                                    <div class="detail-panel-head">
                                        <div class="master-item-meta" style="margin-bottom: 8px;">
                                            <span>REF: ADV-#<%= a.getId() %> // <%= HtmlEscaper.escape(a.getCreatedAt() != null ? a.getCreatedAt().toString() : "") %></span>
                                            <span class="badge badge-info">Advisor #<%= a.getAdvisorId() %></span>
                                        </div>
                                        <h3 class="detail-panel-title">Advisor Recommendation #<%= a.getId() %></h3>
                                    </div>
                                    <div class="detail-section-label">Recommendation</div>
                                    <div class="detail-body"><%= HtmlEscaper.escape(a.getMessage()) %></div>
                                </article>
                            <% } %>
                        </div>
                    </div>
                <% } %>
            </main>
        </div>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
</body>
</html>
