<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.AppUser" %>
<%@ page import="com.pfm.model.Budget" %>
<%@ page import="com.pfm.web.filter.AuthenticationFilter" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.math.BigDecimal" %>
<%@ page import="java.util.List" %>
<%
    String ctx = request.getContextPath();
    String csrfToken = (String) request.getAttribute("csrfToken");
    String successMessage = (String) request.getAttribute("successMessage");
    String warningMessage = (String) request.getAttribute("warningMessage");
    String errorMessage = (String) request.getAttribute("errorMessage");
    String filterMonth = (String) request.getAttribute("filterMonth");

    Budget editBudget = (Budget) request.getAttribute("editBudget");
    Integer editBudgetIdAttr = (Integer) request.getAttribute("editBudgetId");
    boolean isEditing = (editBudget != null) || (editBudgetIdAttr != null);
    int formBudgetId = editBudget != null ? editBudget.getId()
            : (editBudgetIdAttr != null ? editBudgetIdAttr : 0);

    String formCategory = (String) request.getAttribute("formCategory");
    String formMonth = (String) request.getAttribute("formMonth");
    String formLimitAmount = (String) request.getAttribute("formLimitAmount");

    if (editBudget != null && formLimitAmount == null && editBudget.getLimitAmount() != null) {
        formLimitAmount = editBudget.getLimitAmount().toPlainString();
    }

    @SuppressWarnings("unchecked")
    List<Budget> budgets = (List<Budget>) request.getAttribute("budgets");

    int budgetCount = budgets != null ? budgets.size() : 0;
    int exceededCount = 0;
    BigDecimal totalLimit = BigDecimal.ZERO.setScale(2);
    BigDecimal totalSpent = BigDecimal.ZERO.setScale(2);
    if (budgets != null) {
        for (Budget b : budgets) {
            if (b.isExceeded()) exceededCount++;
            if (b.getLimitAmount() != null) totalLimit = totalLimit.add(b.getLimitAmount());
            if (b.getSpentAmount() != null) totalSpent = totalSpent.add(b.getSpentAmount());
        }
    }

    String activeNav = "budgets";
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
    <title>Budget Management — FINORA</title>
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
                        <div class="topbar-crumb">FINORA / USER / <strong>BUDGETS</strong></div>
                        <h1 class="topbar-title">Budget Management</h1>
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
                        <h2 class="workspace-title">Budget Management</h2>
                        <p class="workspace-subtitle">Set monthly category ceilings in &#8377; and monitor real-time utilization.</p>
                    </div>
                    <div class="form-actions">
                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Manage Expenses &rarr;</a>
                    </div>
                </div>
                <% if (successMessage != null && !successMessage.isBlank()) { %>
                    <p class="alert alert-success" role="status"><%= HtmlEscaper.escape(successMessage) %></p>
                <% } %>
                <% if (warningMessage != null && !warningMessage.isBlank()) { %>
                    <p class="alert alert-warning" role="alert"><strong><%= HtmlEscaper.escape(warningMessage) %></strong></p>
                <% } %>
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <section class="kpi-grid" aria-label="Budget overview">
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Active Budgets</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2v20M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value accent"><%= budgetCount %></div>
                        <div class="kpi-meta"><%= (filterMonth != null && !filterMonth.isBlank()) ? "Month: " + HtmlEscaper.escape(filterMonth) : "All months" %></div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Allocated vs Spent</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M3 3v18h18"/><path d="M18 17V9"/><path d="M13 17V5"/><path d="M8 17v-3"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value">&#8377;<%= HtmlEscaper.escape(totalSpent.toPlainString()) %></div>
                        <div class="kpi-meta">of &#8377;<%= HtmlEscaper.escape(totalLimit.toPlainString()) %> total limit</div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Exceeded Budgets</span>
                            <span class="kpi-icon" style="background: <%= exceededCount > 0 ? "var(--danger-soft)" : "var(--emerald-soft)" %>; color: <%= exceededCount > 0 ? "var(--danger)" : "var(--emerald-hover)" %>;" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value" style="color: <%= exceededCount > 0 ? "var(--danger)" : "var(--text)" %>;"><%= exceededCount %></div>
                        <div class="kpi-meta"><%= exceededCount > 0 ? "Needs limit review or spending cut" : "All budgets within limit" %></div>
                    </div>
                </section>

                <section class="card" aria-labelledby="budget-form-heading">
                    <div class="card-header">
                        <h2 id="budget-form-heading" class="card-title"><%= isEditing ? "Edit Budget Limit" : "Create Budget" %></h2>
                        <% if (isEditing && editBudget != null) { %>
                            <span class="badge <%= editBudget.isExceeded() ? "badge-danger" : "badge-success" %>">
                                <%= editBudget.isExceeded() ? "Exceeded" : "Within Limit" %>
                            </span>
                        <% } %>
                    </div>
                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/budgets" class="form-grid" data-disable-on-submit="true">
                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                        <input type="hidden" name="action" value="<%= isEditing ? "update" : "create" %>">
                        <% if (isEditing) { %>
                            <input type="hidden" name="budgetId" value="<%= formBudgetId %>">
                            <% if (editBudget != null) { %>
                                <div class="form-group full" style="grid-column: 1 / -1;">
                                    <p class="alert alert-warning" style="margin: 0;">
                                        <strong>Category:</strong> <%= HtmlEscaper.escape(editBudget.getCategory()) %> &middot;
                                        <strong>Month:</strong> <%= HtmlEscaper.escape(editBudget.getMonth()) %> &middot;
                                        <strong>Spent:</strong> &#8377;<%= HtmlEscaper.escape(editBudget.getSpentAmount() != null ? editBudget.getSpentAmount().toPlainString() : "0.00") %> &middot;
                                        <strong>Remaining:</strong> &#8377;<%= HtmlEscaper.escape(editBudget.getRemainingAmount().toPlainString()) %>
                                    </p>
                                </div>
                            <% } %>
                        <% } else { %>
                            <div class="form-group">
                                <label for="category">Category</label>
                                <input id="category" name="category" type="text" maxlength="50" required
                                       placeholder="e.g. Food" value="<%= HtmlEscaper.escape(formCategory) %>">
                            </div>
                            <div class="form-group">
                                <label for="month">Month (YYYY-MM)</label>
                                <input id="month" name="month" type="text" maxlength="7" required
                                       placeholder="2026-10" value="<%= HtmlEscaper.escape(formMonth) %>">
                            </div>
                        <% } %>
                        <div class="form-group">
                            <label for="limitAmount">Budget Limit (&#8377;)</label>
                            <input id="limitAmount" name="limitAmount" type="text" inputmode="decimal" required
                                   placeholder="0.00" value="<%= HtmlEscaper.escape(formLimitAmount) %>">
                        </div>
                        <div class="form-actions full" style="grid-column: 1 / -1;">
                            <button type="submit" class="btn btn-primary"><%= isEditing ? "Update Limit" : "Create Budget" %></button>
                            <% if (isEditing) { %>
                                <a class="btn btn-secondary" href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Cancel</a>
                            <% } %>
                        </div>
                    </form>
                </section>

                <section class="card" aria-labelledby="budget-list-heading">
                    <div class="card-header">
                        <h2 id="budget-list-heading" class="card-title">Monthly Budgets</h2>
                        <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/user/budgets" class="inline-form" aria-label="Filter by Month">
                            <label for="filterMonth" style="font-size: 12px; color: var(--text-muted);">Month</label>
                            <input id="filterMonth" name="month" type="text" maxlength="7" placeholder="2026-10"
                                   class="inline-input" value="<%= HtmlEscaper.escape(filterMonth) %>">
                            <button type="submit" class="btn btn-secondary btn-sm">Filter</button>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">Clear</a>
                        </form>
                    </div>
                    <% if (budgets == null || budgets.isEmpty()) { %>
                        <div class="empty-state">
                            <strong>No budgets recorded</strong>
                            <span>Create a monthly budget above to track spending limits.</span>
                        </div>
                    <% } else { %>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                    <tr>
                                        <th>Month</th>
                                        <th>Category</th>
                                        <th>Limit</th>
                                        <th>Spent</th>
                                        <th>Remaining</th>
                                        <th>Utilization</th>
                                        <th>Status</th>
                                        <th>Actions</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% for (Budget b : budgets) {
                                        BigDecimal usage = b.getUsagePercent();
                                        double pct = usage != null ? Math.min(100.0, Math.max(0.0, usage.doubleValue())) : 0.0;
                                        boolean isOver = b.isExceeded();
                                        boolean isWarn = !isOver && usage != null && usage.doubleValue() >= 80.0;
                                        String fillCls = isOver ? "is-over" : (isWarn ? "is-warn" : "");
                                    %>
                                        <tr>
                                            <td class="num"><%= HtmlEscaper.escape(b.getMonth()) %></td>
                                            <td><span class="badge badge-neutral"><%= HtmlEscaper.escape(b.getCategory()) %></span></td>
                                            <td class="num">&#8377;<%= HtmlEscaper.escape(b.getLimitAmount() != null ? b.getLimitAmount().toPlainString() : "0.00") %></td>
                                            <td class="num">&#8377;<%= HtmlEscaper.escape(b.getSpentAmount() != null ? b.getSpentAmount().toPlainString() : "0.00") %></td>
                                            <td class="num" style="color: <%= isOver ? "var(--danger-text)" : "var(--text)" %>;">&#8377;<%= HtmlEscaper.escape(b.getRemainingAmount().toPlainString()) %></td>
                                            <td>
                                                <div class="util-wrap">
                                                    <div class="util-bar" aria-hidden="true">
                                                        <div class="util-fill <%= fillCls %>" style="width: <%= String.format(java.util.Locale.ROOT, "%.1f", pct) %>%;"></div>
                                                    </div>
                                                    <span class="num" style="font-size: 12px;"><%= HtmlEscaper.escape(usage != null ? usage.toPlainString() : "0.00") %>%</span>
                                                </div>
                                            </td>
                                            <td>
                                                <% if (isOver) { %>
                                                    <span class="badge badge-danger">Exceeded</span>
                                                <% } else if (isWarn) { %>
                                                    <span class="badge badge-warning">Near Limit</span>
                                                <% } else { %>
                                                    <span class="badge badge-success">Within Limit</span>
                                                <% } %>
                                            </td>
                                            <td>
                                                <div class="inline-form">
                                                    <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/budgets?editId=<%= b.getId() %>">Edit Limit</a>
                                                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/budgets" style="display:inline;" data-confirm="Delete this monthly budget?">
                                                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                                                        <input type="hidden" name="action" value="delete">
                                                        <input type="hidden" name="budgetId" value="<%= b.getId() %>">
                                                        <button type="submit" class="btn btn-danger btn-sm">Delete</button>
                                                    </form>
                                                </div>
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
