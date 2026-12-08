<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="com.pfm.model.Advice" %>
<%@ page import="com.pfm.model.AppUser" %>
<%@ page import="com.pfm.model.Interaction" %>
<%@ page import="com.pfm.web.filter.AuthenticationFilter" %>
<%@ page import="com.pfm.web.util.HtmlEscaper" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Locale" %>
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
    AppUser actor = (AppUser) request.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
    String actorName = actor != null && actor.getName() != null ? actor.getName() : "Advisor";
    String actorEmail = actor != null && actor.getEmail() != null ? actor.getEmail() : "";
    String actorInitials = !actorName.isBlank() ? actorName.trim().substring(0, 1).toUpperCase(Locale.ROOT) : "A";
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Advice &amp; Interactions — FINORA</title>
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
                        <div class="topbar-crumb">FINORA / ADVISOR / <strong>ADVICE &amp; INTERACTIONS</strong></div>
                        <h1 class="topbar-title">Advisor Console</h1>
                    </div>
                </div>
                <div class="topbar-right">
                    <span class="badge">ROLE: ADVISOR</span>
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
                        <h2 class="workspace-title">Advice Management</h2>
                        <p class="workspace-subtitle">Draft and publish financial recommendations for user accounts, and manage advisor-user interaction threads.</p>
                    </div>
                    <div class="form-actions">
                        <a class="btn btn-secondary btn-sm" href="#advice-section">Advice Records</a>
                        <a class="btn btn-secondary btn-sm" href="#interactions-section">Interactions</a>
                    </div>
                </div>

                <% if (successMessage != null && !successMessage.isBlank()) { %>
                    <p class="alert alert-success" role="status"><%= HtmlEscaper.escape(successMessage) %></p>
                <% } %>
                <% if (errorMessage != null && !errorMessage.isBlank()) { %>
                    <p class="alert alert-error" role="alert"><%= HtmlEscaper.escape(errorMessage) %></p>
                <% } %>

                <section class="kpi-grid" aria-label="Advisor summary">
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Published Advice</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value accent"><%= adviceCount %></div>
                        <div class="kpi-meta">Total advice records authored</div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-top">
                            <span class="kpi-label">Logged Interactions</span>
                            <span class="kpi-icon" aria-hidden="true">
                                <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                            </span>
                        </div>
                        <div class="kpi-value"><%= interactionCount %></div>
                        <div class="kpi-meta">Total advisor messages logged</div>
                    </div>
                </section>

                <div id="advice-section" class="split-form-history">
                    <section class="card" aria-labelledby="advice-form-heading">
                        <div class="card-header">
                            <div>
                                <h3 id="advice-form-heading" class="card-title"><%= isEditing ? "Edit Recommendation" : "Create Recommendation" %></h3>
                                <p class="page-subtitle">Issue guidance directly to a user&apos;s Advisor Advice workspace.</p>
                            </div>
                            <% if (isEditing && editAdvice != null) { %>
                                <span class="badge badge-warning">#<%= formAdviceId %> &middot; User #<%= editAdvice.getUserId() %></span>
                            <% } %>
                        </div>
                        <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/advisor/advice" class="auth-form" data-disable-on-submit="true">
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
                            <div class="form-group">
                                <label for="adviceMessage">Recommendation Content</label>
                                <textarea id="adviceMessage" name="message" rows="5" maxlength="2000" required
                                          placeholder="Detail ledger observations, budget adjustments, and target impact..."><%= HtmlEscaper.escape(formAdviceMessage) %></textarea>
                            </div>
                            <div class="form-actions">
                                <button type="submit" class="btn btn-primary" style="flex: 1;"><%= isEditing ? "Update Advice" : "Publish Advice" %> &rarr;</button>
                                <% if (isEditing) { %>
                                    <a class="btn btn-secondary" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice">Cancel</a>
                                <% } %>
                            </div>
                        </form>
                    </section>

                    <section class="card" aria-labelledby="advice-history-heading">
                        <div class="card-header">
                            <div>
                                <h3 id="advice-history-heading" class="card-title">Existing Advice Records</h3>
                                <p class="page-subtitle">Published recommendations authored by your account.</p>
                            </div>
                            <span class="badge badge-neutral"><%= adviceCount %> <%= adviceCount == 1 ? "record" : "records" %></span>
                        </div>
                        <% if (adviceList == null || adviceList.isEmpty()) { %>
                            <div class="empty-state">
                                <strong>No advice records found</strong>
                                <span>Use the form to publish financial advice for a user.</span>
                            </div>
                        <% } else { %>
                            <div class="table-wrap">
                                <table>
                                    <thead>
                                        <tr>
                                            <th>ID</th>
                                            <th>User</th>
                                            <th>Recommendation</th>
                                            <th>Date</th>
                                            <th>Actions</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <% for (Advice a : adviceList) { %>
                                            <tr>
                                                <td class="num" style="text-align: left;">#<%= a.getId() %></td>
                                                <td><span class="badge badge-neutral">User #<%= a.getUserId() %></span></td>
                                                <td><%= HtmlEscaper.escape(a.getMessage()) %></td>
                                                <td class="num" style="text-align: left; white-space: nowrap;"><%= HtmlEscaper.escape(a.getCreatedAt() != null ? a.getCreatedAt().toString() : "") %></td>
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
                </div>

                <div id="interactions-section" class="workspace-header" style="padding-top: 12px;">
                    <div>
                        <h2 class="workspace-title" style="font-size: 28px;">Advisor Interactions</h2>
                        <p class="workspace-subtitle">Send direct messages to user accounts and inspect chronological conversation threads.</p>
                    </div>
                </div>

                <div class="split-form-history">
                    <section class="card" aria-labelledby="send-interaction-heading">
                        <div class="card-header">
                            <h3 id="send-interaction-heading" class="card-title">Send Message to User</h3>
                        </div>
                        <form method="post" action="<%= HtmlEscaper.escape(ctx) %>/advisor/advice" class="auth-form" data-disable-on-submit="true">
                            <input type="hidden" name="_csrf" value="<%= HtmlEscaper.escape(csrfToken) %>">
                            <input type="hidden" name="action" value="sendInteraction">
                            <div class="form-group">
                                <label for="interactionUserId">Target User ID</label>
                                <input id="interactionUserId" name="targetUserId" type="number" min="1" required
                                       placeholder="e.g. 1" value="<%= HtmlEscaper.escape(formInteractionUserId) %>">
                            </div>
                            <div class="form-group">
                                <label for="interactionMessage">Message</label>
                                <textarea id="interactionMessage" name="message" rows="4" maxlength="2000" required
                                          placeholder="Write a direct message to the user..."><%= HtmlEscaper.escape(formInteractionMessage) %></textarea>
                            </div>
                            <button type="submit" class="btn btn-primary" style="width: 100%;">Send Message &rarr;</button>
                        </form>
                    </section>

                    <section class="card" aria-labelledby="conversation-heading">
                        <div class="card-header" style="flex-wrap: wrap;">
                            <h3 id="conversation-heading" class="card-title">User Conversation</h3>
                            <form method="get" action="<%= HtmlEscaper.escape(ctx) %>/advisor/advice" class="inline-form">
                                <label for="filterUserId" style="font-size: 12px; color: var(--text-muted);">User ID</label>
                                <input id="filterUserId" name="userId" type="number" min="1" class="inline-input"
                                       value="<%= HtmlEscaper.escape(filterUserId) %>">
                                <button type="submit" class="btn btn-secondary btn-sm">Load</button>
                                <a class="btn btn-secondary btn-sm" href="<%= HtmlEscaper.escape(ctx) %>/advisor/advice">Clear</a>
                            </form>
                        </div>
                        <% if (selectedUserId != null) { %>
                            <% if (conversation == null || conversation.isEmpty()) { %>
                                <div class="empty-state">
                                    <strong>No conversation messages with User #<%= selectedUserId %></strong>
                                    <span>Send a message to start the thread.</span>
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
                                                    <td class="num" style="text-align: left;">#<%= item.getId() %></td>
                                                    <td><span class="badge badge-neutral">User #<%= item.getUserId() %></span></td>
                                                    <td><%= HtmlEscaper.escape(item.getMessage()) %></td>
                                                    <td class="num" style="text-align: left; white-space: nowrap;"><%= HtmlEscaper.escape(item.getTimestamp() != null ? item.getTimestamp().toString() : "") %></td>
                                                </tr>
                                            <% } %>
                                        </tbody>
                                    </table>
                                </div>
                            <% } %>
                        <% } else { %>
                            <div class="empty-state">
                                <strong>Select a User ID</strong>
                                <span>Enter a User ID and click Load to filter conversation messages.</span>
                            </div>
                        <% } %>
                    </section>
                </div>

                <section class="card" aria-labelledby="interactions-heading">
                    <div class="card-header">
                        <h3 id="interactions-heading" class="card-title">Interaction Records</h3>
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
                                            <td class="num" style="text-align: left;">#<%= item.getId() %></td>
                                            <td><span class="badge badge-neutral">User #<%= item.getUserId() %></span></td>
                                            <td><%= HtmlEscaper.escape(item.getMessage()) %></td>
                                            <td class="num" style="text-align: left; white-space: nowrap;"><%= HtmlEscaper.escape(item.getTimestamp() != null ? item.getTimestamp().toString() : "") %></td>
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
