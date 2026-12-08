<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.AppUser" %>
<%@ page import="com.pfm.model.Expense" %>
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
    String filterStartDate = (String) request.getAttribute("filterStartDate");
    String filterEndDate = (String) request.getAttribute("filterEndDate");

    Expense editExpense = (Expense) request.getAttribute("editExpense");
    Integer editExpenseIdAttr = (Integer) request.getAttribute("editExpenseId");
    boolean isEditing = (editExpense != null) || (editExpenseIdAttr != null);
    int formExpenseId = editExpense != null ? editExpense.getId()
            : (editExpenseIdAttr != null ? editExpenseIdAttr : 0);

    String formCategory = (String) request.getAttribute("formCategory");
    String formAmount = (String) request.getAttribute("formAmount");
    String formExpenseDate = (String) request.getAttribute("formExpenseDate");
    String formNote = (String) request.getAttribute("formNote");

    if (editExpense != null) {
        if (formCategory == null) formCategory = editExpense.getCategory();
        if (formAmount == null && editExpense.getAmount() != null) formAmount = editExpense.getAmount().toPlainString();
        if (formExpenseDate == null && editExpense.getExpenseDate() != null) formExpenseDate = editExpense.getExpenseDate().toString();
        if (formNote == null) formNote = editExpense.getNote();
    }

    @SuppressWarnings("unchecked")
    List<Expense> expenses = (List<Expense>) request.getAttribute("expenses");

    int expenseCount = expenses != null ? expenses.size() : 0;
    BigDecimal displayedTotal = BigDecimal.ZERO.setScale(2);
    if (expenses != null) {
        for (Expense exp : expenses) {
            if (exp.getAmount() != null) {
                displayedTotal = displayedTotal.add(exp.getAmount());
            }
        }
    }

    String activeNav = "expenses";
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
    <title>Expense Management — FINORA</title>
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
                        <div class="topbar-crumb">FINORA / USER / <strong>EXPENSES</strong></div>
                        <h1 class="topbar-title">Expense Management</h1>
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
                        <h2 class="workspace-title">Expense Management</h2>
                        <p class="workspace-subtitle">Record, filter, and maintain your daily expenses in &#8377;.</p>
                    </div>
                    <div class="form-actions">
                        <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/budgets">View Budgets &rarr;</a>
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

                <section class="kpi-grid" aria-label="Expense summary">
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Displayed Expenses</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M2 5h20v14H2z"/><path d="M2 10h20"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value"><%= expenseCount %></div>
                        <div class="kpi-meta"><%= (filterStartDate != null && !filterStartDate.isBlank()) ? "Filtered date range" : "All recorded entries" %></div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Total Spending</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M6 3h12M6 8h12M6 13l8.5 8M6 13h3a4 4 0 0 0 0-8"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value accent">&#8377;<%= HtmlEscaper.escape(displayedTotal.toPlainString()) %></div>
                        <div class="kpi-meta">Sum of displayed expenses</div>
                    </div>
                </section>

                <section class="card" aria-labelledby="expense-form-heading">
                    <div class="card-header">
                        <h2 id="expense-form-heading" class="card-title"><%= isEditing ? "Edit Expense" : "Add Expense" %></h2>
                        <% if (isEditing) { %>
                            <span class="badge badge-warning">Editing #<%= formExpenseId %></span>
                        <% } %>
                    </div>
                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/expenses" class="form-grid" data-disable-on-submit="true">
                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                        <input type="hidden" name="action" value="<%= isEditing ? "update" : "add" %>">
                        <% if (isEditing) { %>
                            <input type="hidden" name="expenseId" value="<%= formExpenseId %>">
                        <% } %>
                        <div class="form-group">
                            <label for="category">Category</label>
                            <input id="category" name="category" type="text" maxlength="50" required
                                   placeholder="e.g. Food, Travel" value="<%= HtmlEscaper.escape(formCategory) %>">
                        </div>
                        <div class="form-group">
                            <label for="amount">Amount (&#8377;)</label>
                            <input id="amount" name="amount" type="text" inputmode="decimal" required
                                   placeholder="0.00" value="<%= HtmlEscaper.escape(formAmount) %>">
                        </div>
                        <div class="form-group">
                            <label for="expenseDate">Date</label>
                            <input id="expenseDate" name="expenseDate" type="date" required
                                   value="<%= HtmlEscaper.escape(formExpenseDate) %>">
                        </div>
                        <div class="form-group">
                            <label for="note">Note</label>
                            <input id="note" name="note" type="text" maxlength="255"
                                   placeholder="Optional description" value="<%= HtmlEscaper.escape(formNote) %>">
                        </div>
                        <div class="form-actions full" style="grid-column: 1 / -1;">
                            <button type="submit" class="btn btn-primary"><%= isEditing ? "Update Expense" : "Add Expense" %></button>
                            <% if (isEditing) { %>
                                <a class="btn btn-secondary" href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Cancel</a>
                            <% } %>
                        </div>
                    </form>
                </section>

                <section class="card" aria-labelledby="expense-list-heading">
                    <div class="card-header">
                        <h2 id="expense-list-heading" class="card-title">Expense Ledger</h2>
                        <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/user/expenses" class="inline-form" aria-label="Filter by Date Range">
                            <label for="startDate" style="font-size: 12px; color: var(--text-muted);">From</label>
                            <input id="startDate" name="startDate" type="date" style="width: auto; min-height: 30px; padding: 4px 8px; font-size: 13px;"
                                   value="<%= HtmlEscaper.escape(filterStartDate) %>">
                            <label for="endDate" style="font-size: 12px; color: var(--text-muted);">To</label>
                            <input id="endDate" name="endDate" type="date" style="width: auto; min-height: 30px; padding: 4px 8px; font-size: 13px;"
                                   value="<%= HtmlEscaper.escape(filterEndDate) %>">
                            <button type="submit" class="btn btn-secondary btn-sm">Filter</button>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/expenses">Clear</a>
                        </form>
                    </div>
                    <% if (expenses == null || expenses.isEmpty()) { %>
                        <div class="empty-state">
                            <strong>No expenses recorded</strong>
                            <span>Add your first expense above or adjust your date range filter.</span>
                        </div>
                    <% } else { %>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                    <tr>
                                        <th>Date</th>
                                        <th>Category</th>
                                        <th>Amount</th>
                                        <th>Note</th>
                                        <th>Actions</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% for (Expense exp : expenses) { %>
                                        <tr>
                                            <td class="num" style="white-space: nowrap;"><%= HtmlEscaper.escape(exp.getExpenseDate() != null ? exp.getExpenseDate().toString() : "") %></td>
                                            <td><span class="badge badge-neutral"><%= HtmlEscaper.escape(exp.getCategory()) %></span></td>
                                            <td class="num">&#8377;<%= HtmlEscaper.escape(exp.getAmount() != null ? exp.getAmount().toPlainString() : "0.00") %></td>
                                            <td><%= HtmlEscaper.escape(exp.getNote() != null && !exp.getNote().isBlank() ? exp.getNote() : "—") %></td>
                                            <td>
                                                <div class="inline-form">
                                                    <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/user/expenses?editId=<%= exp.getId() %>">Edit</a>
                                                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/user/expenses" style="display:inline;" data-confirm="Delete this expense record?">
                                                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                                                        <input type="hidden" name="action" value="delete">
                                                        <input type="hidden" name="expenseId" value="<%= exp.getId() %>">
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
