<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.Advice" %>
<%@ page import="com.pfm.model.Interaction" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.util.List" %>
<%
    String ctx = request.getContextPath();
    String csrfToken = (String) request.getAttribute("csrfToken");
    String successMessage = (String) request.getAttribute("successMessage");
    String errorMessage = (String) request.getAttribute("errorMessage");

    Advice editAdvice = (Advice) request.getAttribute("editAdvice");
    Integer editAdviceIdAttr = (Integer) request.getAttribute("editAdviceId");
    boolean isEditing = (editAdvice != null) || (editAdviceIdAttr != null);
    int formAdviceId = editAdvice != null ? editAdvice.getId()
            : (editAdviceIdAttr != null ? editAdviceIdAttr : 0);

    String formTargetUserId = (String) request.getAttribute("formTargetUserId");
    String formAdviceMessage = (String) request.getAttribute("formAdviceMessage");
    if (editAdvice != null && formAdviceMessage == null) {
        formAdviceMessage = editAdvice.getMessage();
    }

    String filterUserId = (String) request.getAttribute("filterUserId");
    Integer selectedUserId = (Integer) request.getAttribute("selectedUserId");
    String formInteractionUserId = (String) request.getAttribute("formInteractionUserId");
    if (formInteractionUserId == null && selectedUserId != null) {
        formInteractionUserId = String.valueOf(selectedUserId);
    }
    String formInteractionMessage = (String) request.getAttribute("formInteractionMessage");

    @SuppressWarnings("unchecked")
    List<Advice> adviceList = (List<Advice>) request.getAttribute("adviceList");
    @SuppressWarnings("unchecked")
    List<Interaction> interactions = (List<Interaction>) request.getAttribute("interactions");
    @SuppressWarnings("unchecked")
    List<Interaction> conversation = (List<Interaction>) request.getAttribute("conversation");

    int adviceCount = adviceList != null ? adviceList.size() : 0;
    int interactionCount = interactions != null ? interactions.size() : 0;

    String activeNav = "advice";
    String navRole = "ADVISOR";
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Advisor Console - Personal Finance Management Platform</title>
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
                        <h1 class="page-title">Advisor Console</h1>
                        <p class="page-subtitle">Manage personalized financial advice and user conversations.</p>
                    </div>
                </div>
                <span class="badge badge-info">ADVISOR</span>
            </header>
            <main id="main-content" tabindex="-1" class="content-wrap">
                <% if (successMessage != null && !successMessage.isBlank()) { %>
                    <p class="alert alert-success" role="status"><%= HtmlEscaper.escape(successMessage) %></p>
                <% } %>
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <section class="kpi-grid" aria-label="Advisor overview">
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Published Advice</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value accent"><%= adviceCount %></div>
                        <div class="kpi-meta">Total advice records created</div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Interactions</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value"><%= interactionCount %></div>
                        <div class="kpi-meta">Total advisor messages logged</div>
                    </div>
                </section>

                <section class="card" aria-labelledby="advice-form-heading">
                    <div class="card-header">
                        <h2 id="advice-form-heading" class="card-title"><%= isEditing ? "Edit Advice" : "Create Financial Advice" %></h2>
                        <% if (isEditing && editAdvice != null) { %>
                            <span class="badge badge-warning">Editing #<%= formAdviceId %> &middot; User #<%= editAdvice.getUserId() %></span>
                        <% } %>
                    </div>
                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/advisor/advice" class="form-grid" data-disable-on-submit="true">
                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                        <input type="hidden" name="action" value="<%= isEditing ? "updateAdvice" : "createAdvice" %>">
                        <% if (isEditing) { %>
                            <input type="hidden" name="adviceId" value="<%= formAdviceId %>">
                        <% } else { %>
                            <div class="form-group">
                                <label for="targetUserId">Target User ID</label>
                                <input id="targetUserId" name="targetUserId" type="number" min="1" required
                                       placeholder="e.g. 1" value="<%= HtmlEscaper.escape(formTargetUserId) %>">
                            </div>
                        <% } %>
                        <div class="form-group full">
                            <label for="adviceMessage">Advice Message</label>
                            <textarea id="adviceMessage" name="message" rows="3" maxlength="2000" required
                                      placeholder="Provide actionable financial guidance..."><%= HtmlEscaper.escape(formAdviceMessage) %></textarea>
                        </div>
                        <div class="form-actions full" style="grid-column: 1 / -1;">
                            <button type="submit" class="btn btn-primary"><%= isEditing ? "Update Advice" : "Create Advice" %></button>
                            <% if (isEditing) { %>
                                <a class="btn btn-secondary" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice">Cancel</a>
                            <% } %>
                        </div>
                    </form>
                </section>

                <section class="card" aria-labelledby="advice-history-heading">
                    <div class="card-header">
                        <h2 id="advice-history-heading" class="card-title">Advice History</h2>
                        <span class="badge badge-neutral"><%= adviceCount %> <%= adviceCount == 1 ? "record" : "records" %></span>
                    </div>
                    <% if (adviceList == null || adviceList.isEmpty()) { %>
                        <div class="empty-state">
                            <strong>No advice records found</strong>
                            <span>Use the form above to create advice for a user.</span>
                        </div>
                    <% } else { %>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                    <tr>
                                        <th>ID</th>
                                        <th>Target User</th>
                                        <th>Message</th>
                                        <th>Created At</th>
                                        <th>Actions</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% for (Advice a : adviceList) { %>
                                        <tr>
                                            <td class="num">#<%= a.getId() %></td>
                                            <td><span class="badge badge-neutral">User #<%= a.getUserId() %></span></td>
                                            <td><%= HtmlEscaper.escape(a.getMessage()) %></td>
                                            <td class="num"><%= HtmlEscaper.escape(a.getCreatedAt() != null ? a.getCreatedAt().toString() : "") %></td>
                                            <td>
                                                <div class="inline-form">
                                                    <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice?editId=<%= a.getId() %>">Edit</a>
                                                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/advisor/advice" style="display:inline;" data-confirm="Delete this advice record?">
                                                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                                                        <input type="hidden" name="action" value="deleteAdvice">
                                                        <input type="hidden" name="adviceId" value="<%= a.getId() %>">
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

                <section class="card" aria-labelledby="send-interaction-heading">
                    <div class="card-header">
                        <h2 id="send-interaction-heading" class="card-title">Send Message to User</h2>
                    </div>
                    <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/advisor/advice" class="form-grid" data-disable-on-submit="true">
                        <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                        <input type="hidden" name="action" value="sendInteraction">
                        <div class="form-group">
                            <label for="interactionUserId">Target User ID</label>
                            <input id="interactionUserId" name="targetUserId" type="number" min="1" required
                                   placeholder="e.g. 1" value="<%= HtmlEscaper.escape(formInteractionUserId) %>">
                        </div>
                        <div class="form-group full">
                            <label for="interactionMessage">Message</label>
                            <textarea id="interactionMessage" name="message" rows="3" maxlength="2000" required
                                      placeholder="Write a direct message to the user..."><%= HtmlEscaper.escape(formInteractionMessage) %></textarea>
                        </div>
                        <div class="form-actions full" style="grid-column: 1 / -1;">
                            <button type="submit" class="btn btn-primary">Send Message</button>
                        </div>
                    </form>
                </section>

                <section class="card" aria-labelledby="conversation-heading">
                    <div class="card-header">
                        <h2 id="conversation-heading" class="card-title">User Conversation</h2>
                        <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/advisor/advice" class="inline-form">
                            <label for="filterUserId" style="font-size: 12px; color: var(--text-muted);">User ID</label>
                            <input id="filterUserId" name="userId" type="number" min="1" class="inline-input"
                                   value="<%= HtmlEscaper.escape(filterUserId) %>">
                            <button type="submit" class="btn btn-secondary btn-sm">Load Conversation</button>
                            <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice">Clear</a>
                        </form>
                    </div>
                    <% if (selectedUserId != null) { %>
                        <% if (conversation == null || conversation.isEmpty()) { %>
                            <div class="empty-state">
                                <strong>No conversation messages with User #<%= selectedUserId %></strong>
                                <span>Send a message above to start the thread.</span>
                            </div>
                        <% } else { %>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                        <tr>
                                            <th>ID</th>
                                            <th>User</th>
                                            <th>Message</th>
                                            <th>Timestamp</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <% for (Interaction item : conversation) { %>
                                            <tr>
                                                <td class="num">#<%= item.getId() %></td>
                                                <td><span class="badge badge-neutral">User #<%= item.getUserId() %></span></td>
                                                <td><%= HtmlEscaper.escape(item.getMessage()) %></td>
                                                <td class="num"><%= HtmlEscaper.escape(item.getTimestamp() != null ? item.getTimestamp().toString() : "") %></td>
                                            </tr>
                                        <% } %>
                                    </tbody>
                                </table>
                            </div>
                        <% } %>
                    <% } else { %>
                        <div class="empty-state">
                            <strong>Select a User ID</strong>
                            <span>Enter a User ID above and click Load Conversation to filter messages.</span>
                        </div>
                    <% } %>
                </section>

                <section class="card" aria-labelledby="interactions-heading">
                    <div class="card-header">
                        <h2 id="interactions-heading" class="card-title">All Advisor Interactions</h2>
                        <span class="badge badge-neutral"><%= interactionCount %> total</span>
                    </div>
                    <% if (interactions == null || interactions.isEmpty()) { %>
                        <div class="empty-state">
                            <strong>No interactions recorded</strong>
                            <span>Messages sent to users will appear here.</span>
                        </div>
                    <% } else { %>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                    <tr>
                                        <th>ID</th>
                                        <th>User</th>
                                        <th>Message</th>
                                        <th>Timestamp</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% for (Interaction item : interactions) { %>
                                        <tr>
                                            <td class="num">#<%= item.getId() %></td>
                                            <td><span class="badge badge-neutral">User #<%= item.getUserId() %></span></td>
                                            <td><%= HtmlEscaper.escape(item.getMessage()) %></td>
                                            <td class="num"><%= HtmlEscaper.escape(item.getTimestamp() != null ? item.getTimestamp().toString() : "") %></td>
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
