<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.AppUser" %>
<%@ page import="com.pfm.model.Goal" %>
<%@ page import="com.pfm.model.GoalStatus" %>
<%@ page import="com.pfm.web.filter.AuthenticationFilter" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.math.BigDecimal" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Map" %>
<%
    String ctx = request.getContextPath();
    String csrfToken = (String) request.getAttribute("csrfToken");
    String successMessage = (String) request.getAttribute("successMessage");
    String warningMessage = (String) request.getAttribute("warningMessage");
    String errorMessage = (String) request.getAttribute("errorMessage");

    Goal editGoal = (Goal) request.getAttribute("editGoal");
    Integer editGoalIdAttr = (Integer) request.getAttribute("editGoalId");
    boolean isEditing = (editGoal != null) || (editGoalIdAttr != null);
    int formGoalId = editGoal != null ? editGoal.getId()
            : (editGoalIdAttr != null ? editGoalIdAttr : 0);

    String formGoalName = (String) request.getAttribute("formGoalName");
    String formDescription = (String) request.getAttribute("formDescription");
    String formTargetAmount = (String) request.getAttribute("formTargetAmount");
    String formDeadline = (String) request.getAttribute("formDeadline");

    if (editGoal != null) {
        if (formGoalName == null) formGoalName = editGoal.getGoalName();
        if (formDescription == null) formDescription = editGoal.getDescription();
        if (formTargetAmount == null && editGoal.getTargetAmount() != null) {
            formTargetAmount = editGoal.getTargetAmount().toPlainString();
        }
        if (formDeadline == null && editGoal.getDeadline() != null) {
            formDeadline = editGoal.getDeadline().toString();
        }
    }

    @SuppressWarnings("unchecked")
    List<Goal> goals = (List<Goal>) request.getAttribute("goals");
    @SuppressWarnings("unchecked")
    Map<Integer, BigDecimal> remainingAmounts = (Map<Integer, BigDecimal>) request.getAttribute("remainingAmounts");
    @SuppressWarnings("unchecked")
    Map<Integer, BigDecimal> progressPercents = (Map<Integer, BigDecimal>) request.getAttribute("progressPercents");

    int totalGoals = goals != null ? goals.size() : 0;
    int completedGoals = 0;
    BigDecimal totalSaved = BigDecimal.ZERO.setScale(2);
    if (goals != null) {
        for (Goal g : goals) {
            if (g.getStatus() == GoalStatus.COMPLETED) completedGoals++;
            if (g.getSavedAmount() != null) totalSaved = totalSaved.add(g.getSavedAmount());
        }
    }

    String activeNav = "goals";
    String navRole = "USER";
    AppUser actor = (AppUser) request.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
    String actorName = actor != null && actor.getName() != null ? actor.getName() : "User";
    String actorEmail = actor != null && actor.getEmail() != null ? actor.getEmail() : "";
    String actorInitials = !actorName.isBlank() ? actorName.trim().substring(0, 1).toUpperCase(java.util.Locale.ROOT) : "U";
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Financial Goals — FINORA</title>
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
                        <div class="topbar-crumb">FINORA / USER / <strong>GOALS</strong></div>
                        <h1 class="topbar-title">Financial Goals</h1>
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
                        <h2 class="workspace-title">Financial Goals</h2>
                        <p class="workspace-subtitle">Define savings targets in &#8377;, record contributions, and track completion.</p>
                    </div>
                    <div class="form-actions">
                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/reports">View Reports &rarr;</a>
                    </div>
                </div>
                <% if (successMessage != null && !successMessage.isBlank()) { %>
                    <p class="alert alert-success" role="status"><%= HtmlEscaper.escape(successMessage) %></p>
                <% } %>
                <% if (warningMessage != null && !warningMessage.isBlank()) { %>
                    <p class="alert alert-warning" role="status"><strong><%= HtmlEscaper.escape(warningMessage) %></strong></p>
                <% } %>
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <section class="kpi-grid" aria-label="Goals overview">
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Total Goals</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value"><%= totalGoals %></div>
                        <div class="kpi-meta"><%= completedGoals %> completed</div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Total Saved</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M6 3h12M6 8h12M6 13l8.5 8M6 13h3a4 4 0 0 0 0-8"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value accent">&#8377;<%= HtmlEscaper.escape(totalSaved.toPlainString()) %></div>
                        <div class="kpi-meta">Cumulative savings across goals</div>
                    </div>
                </section>

                <section class="card" aria-labelledby="goal-form-heading">
                    <div class="card-header">
                        <h2 id="goal-form-heading" class="card-title"><%= isEditing ? "Edit Goal" : "Create Goal" %></h2>
                        <% if (isEditing) { %>
                            <span class="badge badge-warning">Editing #<%= formGoalId %></span>
                        <% } %>
                    </div>
                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/goals" class="form-grid" data-disable-on-submit="true">
                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                        <input type="hidden" name="action" value="<%= isEditing ? "update" : "create" %>">
                        <% if (isEditing) { %>
                            <input type="hidden" name="goalId" value="<%= formGoalId %>">
                        <% } %>
                        <div class="form-group">
                            <label for="goalName">Goal Name</label>
                            <input id="goalName" name="goalName" type="text" maxlength="100" required
                                   placeholder="e.g. Emergency Fund" value="<%= HtmlEscaper.escape(formGoalName) %>">
                        </div>
                        <div class="form-group">
                            <label for="description">Description</label>
                            <input id="description" name="description" type="text" maxlength="255"
                                   placeholder="Optional details" value="<%= HtmlEscaper.escape(formDescription) %>">
                        </div>
                        <div class="form-group">
                            <label for="targetAmount">Target Amount (&#8377;)</label>
                            <input id="targetAmount" name="targetAmount" type="text" inputmode="decimal" required
                                   placeholder="0.00" value="<%= HtmlEscaper.escape(formTargetAmount) %>">
                        </div>
                        <div class="form-group">
                            <label for="deadline">Deadline (Optional)</label>
                            <input id="deadline" name="deadline" type="date"
                                   value="<%= HtmlEscaper.escape(formDeadline) %>">
                        </div>
                        <div class="form-actions full" style="grid-column: 1 / -1;">
                            <button type="submit" class="btn btn-primary"><%= isEditing ? "Update Goal" : "Create Goal" %></button>
                            <% if (isEditing) { %>
                                <a class="btn btn-secondary" href="<%= HtmlEscaper.escape(ctx) %>/user/goals">Cancel</a>
                            <% } %>
                        </div>
                    </form>
                </section>

                <section class="card" aria-labelledby="goal-list-heading">
                    <div class="card-header">
                        <h2 id="goal-list-heading" class="card-title">Your Financial Goals</h2>
                        <span class="badge badge-neutral"><%= totalGoals %> <%= totalGoals == 1 ? "goal" : "goals" %></span>
                    </div>
                    <% if (goals == null || goals.isEmpty()) { %>
                        <div class="empty-state">
                            <strong>No financial goals recorded</strong>
                            <span>Create a savings goal above to start tracking your progress.</span>
                        </div>
                    <% } else { %>
                        <div class="goal-grid">
                            <% for (Goal g : goals) {
                                BigDecimal rem = remainingAmounts != null ? remainingAmounts.get(g.getId()) : null;
                                BigDecimal prog = progressPercents != null ? progressPercents.get(g.getId()) : null;
                                boolean isCompleted = g.getStatus() == GoalStatus.COMPLETED;
                            %>
                                <article class="goal-card<%= isCompleted ? " is-completed" : "" %>">
                                    <div class="card-header" style="margin-bottom: 0;">
                                        <div>
                                            <h3 style="margin: 0; font-size: 15px;"><%= HtmlEscaper.escape(g.getGoalName()) %></h3>
                                            <% if (g.getDescription() != null && !g.getDescription().isBlank()) { %>
                                                <p class="page-subtitle"><%= HtmlEscaper.escape(g.getDescription()) %></p>
                                            <% } %>
                                        </div>
                                        <span class="badge <%= isCompleted ? "badge-success" : "badge-info" %>">
                                            <%= HtmlEscaper.escape(g.getStatus() != null ? g.getStatus().name() : "") %>
                                        </span>
                                    </div>
                                    <div class="goal-metrics">
                                        <div>
                                            <span>Target</span>
                                            <strong class="num">&#8377;<%= HtmlEscaper.escape(g.getTargetAmount() != null ? g.getTargetAmount().toPlainString() : "0.00") %></strong>
                                        </div>
                                        <div>
                                            <span>Saved</span>
                                            <strong class="num" style="color: var(--emerald-hover);">&#8377;<%= HtmlEscaper.escape(g.getSavedAmount() != null ? g.getSavedAmount().toPlainString() : "0.00") %></strong>
                                        </div>
                                        <div>
                                            <span>Remaining</span>
                                            <strong class="num">&#8377;<%= HtmlEscaper.escape(rem != null ? rem.toPlainString() : "0.00") %></strong>
                                        </div>
                                    </div>
                                    <%
                                        double progVal = prog != null ? Math.min(100.0, Math.max(0.0, prog.doubleValue())) : 0.0;
                                    %>
                                    <div class="progress-cell" style="justify-content: space-between;">
                                        <div class="util-bar" style="flex: 1;" aria-hidden="true">
                                            <div class="util-fill" style="width: <%= String.format(java.util.Locale.ROOT, "%.1f", progVal) %>%;"></div>
                                        </div>
                                        <span class="num"><%= HtmlEscaper.escape(prog != null ? prog.toPlainString() : "0.00") %>%</span>
                                    </div>
                                    <div style="font-size: 12px; color: var(--text-muted);">
                                        Deadline: <strong class="num" style="color: var(--text);"><%= HtmlEscaper.escape(g.getDeadline() != null ? g.getDeadline().toString() : "No deadline") %></strong>
                                    </div>
                                    <div class="form-actions" style="margin-top: 2px;">
                                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/goals?editId=<%= g.getId() %>">Edit</a>
                                        <% if (!isCompleted) { %>
                                            <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/goals" class="inline-form">
                                                <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                                                <input type="hidden" name="action" value="contribute">
                                                <input type="hidden" name="goalId" value="<%= g.getId() %>">
                                                <label for="contrib-<%= g.getId() %>" style="position:absolute;width:1px;height:1px;overflow:hidden;">Add savings amount</label>
                                                <input id="contrib-<%= g.getId() %>" name="contribution" type="text"
                                                       inputmode="decimal" class="inline-input" placeholder="0.00" required>
                                                <button type="submit" class="btn btn-primary btn-sm">Add Savings</button>
                                            </form>
                                        <% } %>
                                    </div>
                                </article>
                            <% } %>
                        </div>
                    <% } %>
                </section>
            </main>
        </div>
    </div>
    <%@ include file="/WEB-INF/views/includes/scripts.jspf" %>
</body>
</html>
