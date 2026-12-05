package com.pfm.web.servlet;

import com.pfm.dao.AdviceDao;
import com.pfm.dao.InteractionDao;
import com.pfm.dao.UserDao;
import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Advice;
import com.pfm.model.AppUser;
import com.pfm.model.FinancialAdvisor;
import com.pfm.model.Interaction;
import com.pfm.model.User;
import com.pfm.service.AdviceService;
import com.pfm.service.InteractionService;
import com.pfm.web.filter.AuthenticationFilter;
import com.pfm.web.security.CsrfTokenManager;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdvisorServletTest {

    private static final String CONTEXT_PATH = "/pfm";
    private static final String ADVICE_JSP = "/WEB-INF/views/advisor/advice.jsp";

    private static final class RecordingAdviceService extends AdviceService {
        AppUser lastActor;
        int lastTargetUserId = -1;
        int lastAdviceId = -1;
        String lastMessage;
        final List<String> calls = new ArrayList<>();
        List<Advice> adviceToReturn = new ArrayList<>();
        RuntimeException toThrow;
        RuntimeException mutationToThrow;

        RecordingAdviceService() {
            super(new AdviceDao(), new UserDao());
        }

        @Override
        public Advice createAdvice(AppUser actor, int targetUserId, String message) {
            calls.add("createAdvice");
            lastActor = actor;
            lastTargetUserId = targetUserId;
            lastMessage = message;
            if (mutationToThrow != null) throw mutationToThrow;
            if (toThrow != null) throw toThrow;
            return new Advice(1, actor.getId(), targetUserId, message);
        }

        @Override
        public List<Advice> getAdviceByAdvisor(AppUser actor) {
            calls.add("getAdviceByAdvisor");
            lastActor = actor;
            if (toThrow != null) throw toThrow;
            return adviceToReturn;
        }

        @Override
        public Advice updateAdvice(AppUser actor, int adviceId, String newMessage) {
            calls.add("updateAdvice");
            lastActor = actor;
            lastAdviceId = adviceId;
            lastMessage = newMessage;
            if (mutationToThrow != null) throw mutationToThrow;
            if (toThrow != null) throw toThrow;
            return new Advice(adviceId, actor.getId(), 20, newMessage);
        }

        @Override
        public void deleteAdvice(AppUser actor, int adviceId) {
            calls.add("deleteAdvice");
            lastActor = actor;
            lastAdviceId = adviceId;
            if (mutationToThrow != null) throw mutationToThrow;
            if (toThrow != null) throw toThrow;
        }
    }

    private static final class RecordingInteractionService extends InteractionService {
        AppUser lastActor;
        int lastTargetUserId = -1;
        String lastMessage;
        final List<String> calls = new ArrayList<>();
        List<Interaction> interactionsToReturn = new ArrayList<>();
        List<Interaction> conversationToReturn = new ArrayList<>();
        RuntimeException toThrow;
        RuntimeException mutationToThrow;

        RecordingInteractionService() {
            super(new InteractionDao(), new UserDao());
        }

        @Override
        public Interaction sendMessage(AppUser actor, int targetUserId, String message) {
            calls.add("sendMessage");
            lastActor = actor;
            lastTargetUserId = targetUserId;
            lastMessage = message;
            if (mutationToThrow != null) throw mutationToThrow;
            if (toThrow != null) throw toThrow;
            return new Interaction(1, actor.getId(), targetUserId, message);
        }

        @Override
        public List<Interaction> getAdvisorInteractions(AppUser actor) {
            calls.add("getAdvisorInteractions");
            lastActor = actor;
            if (toThrow != null) throw toThrow;
            return interactionsToReturn;
        }

        @Override
        public List<Interaction> getConversation(AppUser actor, int otherParticipantId) {
            calls.add("getConversation");
            lastActor = actor;
            lastTargetUserId = otherParticipantId;
            if (mutationToThrow != null) throw mutationToThrow;
            if (toThrow != null) throw toThrow;
            return conversationToReturn;
        }
    }

    private static final class MockHttpState {
        String method = "GET";
        String requestUri = CONTEXT_PATH + "/advisor/advice";
        final Map<String, String> params = new HashMap<>();
        final Map<String, Object> reqAttrs = new HashMap<>();
        final Map<String, Object> sessionAttrs = new HashMap<>();
        int status = HttpServletResponse.SC_OK;
        String errorMessage;
        String redirectedTo;
        String forwardedTo;
        boolean sessionExists = true;

        HttpSession sessionProxy() {
            return (HttpSession) Proxy.newProxyInstance(
                    HttpSession.class.getClassLoader(),
                    new Class<?>[]{HttpSession.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "getId" -> "sess-1";
                        case "getAttribute" -> sessionAttrs.get((String) args[0]);
                        case "setAttribute" -> { sessionAttrs.put((String) args[0], args[1]); yield null; }
                        case "removeAttribute" -> { sessionAttrs.remove((String) args[0]); yield null; }
                        default -> null;
                    });
        }

        HttpServletRequest requestProxy() {
            return (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "getMethod" -> method;
                        case "getContextPath" -> CONTEXT_PATH;
                        case "getRequestURI" -> requestUri;
                        case "getParameter" -> params.get((String) args[0]);
                        case "getAttribute" -> reqAttrs.get((String) args[0]);
                        case "setAttribute" -> { reqAttrs.put((String) args[0], args[1]); yield null; }
                        case "getSession" -> {
                            if (args == null || args.length == 0 || Boolean.TRUE.equals(args[0])) {
                                sessionExists = true;
                                yield sessionProxy();
                            }
                            yield sessionExists ? sessionProxy() : null;
                        }
                        case "getRequestDispatcher" -> {
                            String path = (String) args[0];
                            yield (RequestDispatcher) Proxy.newProxyInstance(
                                    RequestDispatcher.class.getClassLoader(),
                                    new Class<?>[]{RequestDispatcher.class},
                                    (dp, dm, dargs) -> {
                                        if ("forward".equals(dm.getName())) {
                                            forwardedTo = path;
                                        }
                                        return null;
                                    });
                        }
                        default -> null;
                    });
        }

        HttpServletResponse responseProxy() {
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "setStatus" -> { status = (Integer) args[0]; yield null; }
                        case "getStatus" -> status;
                        case "sendRedirect" -> {
                            status = HttpServletResponse.SC_FOUND;
                            redirectedTo = (String) args[0];
                            yield null;
                        }
                        case "sendError" -> {
                            status = (Integer) args[0];
                            if (args.length > 1) errorMessage = (String) args[1];
                            yield null;
                        }
                        default -> null;
                    });
        }
    }

    private static FinancialAdvisor advisorActor(int id) {
        return new FinancialAdvisor(id, "Advisor", "adv@example.com", "hash");
    }

    private static MockHttpState authenticatedState(AppUser actor, String method) {
        MockHttpState state = new MockHttpState();
        state.method = method;
        state.reqAttrs.put(AuthenticationFilter.REQUEST_ACTOR_ATTR, actor);
        state.sessionAttrs.put(CsrfTokenManager.SESSION_TOKEN_ATTR, "valid-csrf-token");
        return state;
    }

    @Test
    void doGetLoadsAdviceAndInteractionsWithoutMutations() throws Exception {
        RecordingAdviceService adviceSvc = new RecordingAdviceService();
        RecordingInteractionService interactionSvc = new RecordingInteractionService();
        FinancialAdvisor adv = advisorActor(5);
        Advice a = new Advice(1, 5, 20, "Save 20%");
        Interaction i = new Interaction(2, 5, 20, "Check budget");
        adviceSvc.adviceToReturn = List.of(a);
        interactionSvc.interactionsToReturn = List.of(i);

        MockHttpState state = authenticatedState(adv, "GET");
        new AdvisorServlet(adviceSvc, interactionSvc).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(ADVICE_JSP, state.forwardedTo);
        assertEquals(List.of("getAdviceByAdvisor"), adviceSvc.calls);
        assertEquals(List.of("getAdvisorInteractions"), interactionSvc.calls);
        assertEquals(List.of(a), state.reqAttrs.get("adviceList"));
        assertEquals(List.of(i), state.reqAttrs.get("interactions"));
        assertNotNull(state.reqAttrs.get(CsrfTokenManager.REQUEST_TOKEN_ATTR));
    }

    @Test
    void doGetLoadsConversationAndOwnedEditAdvice() throws Exception {
        RecordingAdviceService adviceSvc = new RecordingAdviceService();
        RecordingInteractionService interactionSvc = new RecordingInteractionService();
        FinancialAdvisor adv = advisorActor(5);
        Advice owned = new Advice(9, 5, 20, "Original advice");
        Interaction msg = new Interaction(3, 5, 20, "Hello");
        adviceSvc.adviceToReturn = List.of(owned);
        interactionSvc.conversationToReturn = List.of(msg);

        MockHttpState state = authenticatedState(adv, "GET");
        state.params.put("userId", "20");
        state.params.put("editId", "9");
        new AdvisorServlet(adviceSvc, interactionSvc).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_OK, state.status);
        assertEquals(List.of("getAdvisorInteractions", "getConversation"), interactionSvc.calls);
        assertEquals(20, interactionSvc.lastTargetUserId);
        assertEquals(20, state.reqAttrs.get("selectedUserId"));
        assertEquals(List.of(msg), state.reqAttrs.get("conversation"));
        assertEquals(owned, state.reqAttrs.get("editAdvice"));
    }

    @Test
    void doGetRejectsNonOwnedEditIdWith403() throws Exception {
        RecordingAdviceService adviceSvc = new RecordingAdviceService();
        RecordingInteractionService interactionSvc = new RecordingInteractionService();
        adviceSvc.adviceToReturn = List.of(new Advice(1, 5, 20, "Mine"));

        MockHttpState state = authenticatedState(advisorActor(5), "GET");
        state.params.put("editId", "999");
        new AdvisorServlet(adviceSvc, interactionSvc).doGet(state.requestProxy(), state.responseProxy());

        assertEquals(HttpServletResponse.SC_FORBIDDEN, state.status);
    }

    @Test
    void deniesMissingActorAndWrongRoleWith403() throws Exception {
        RecordingAdviceService adviceSvc = new RecordingAdviceService();
        RecordingInteractionService interactionSvc = new RecordingInteractionService();

        MockHttpState missing = new MockHttpState();
        new AdvisorServlet(adviceSvc, interactionSvc).doGet(missing.requestProxy(), missing.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, missing.status);
        assertTrue(adviceSvc.calls.isEmpty());

        User regularUser = new User(10, "User", "u@example.com", "hash");
        MockHttpState wrongRolePost = authenticatedState(regularUser, "POST");
        wrongRolePost.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        wrongRolePost.params.put("action", "createAdvice");
        new AdvisorServlet(adviceSvc, interactionSvc).doPost(wrongRolePost.requestProxy(), wrongRolePost.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, wrongRolePost.status);
        assertTrue(adviceSvc.calls.isEmpty());
        assertTrue(interactionSvc.calls.isEmpty());
    }

    @Test
    void doPostCreateUpdateDeleteAdviceAndSendInteractionUsePrg() throws Exception {
        FinancialAdvisor adv = advisorActor(5);

        RecordingAdviceService a1 = new RecordingAdviceService();
        RecordingInteractionService i1 = new RecordingInteractionService();
        MockHttpState createState = authenticatedState(adv, "POST");
        createState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        createState.params.put("action", "createAdvice");
        createState.params.put("advisorId", "999");
        createState.params.put("targetUserId", "20");
        createState.params.put("message", "Build emergency fund");
        new AdvisorServlet(a1, i1).doPost(createState.requestProxy(), createState.responseProxy());
        assertEquals(HttpServletResponse.SC_FOUND, createState.status);
        assertEquals(CONTEXT_PATH + "/advisor/advice?adviceCreated=1", createState.redirectedTo);
        assertEquals(List.of("createAdvice"), a1.calls);
        assertEquals(adv, a1.lastActor);
        assertEquals(20, a1.lastTargetUserId);
        assertEquals("Build emergency fund", a1.lastMessage);

        RecordingAdviceService a2 = new RecordingAdviceService();
        MockHttpState updateState = authenticatedState(adv, "POST");
        updateState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        updateState.params.put("action", "updateAdvice");
        updateState.params.put("adviceId", "7");
        updateState.params.put("message", "Updated advice");
        new AdvisorServlet(a2, new RecordingInteractionService()).doPost(updateState.requestProxy(), updateState.responseProxy());
        assertEquals(HttpServletResponse.SC_FOUND, updateState.status);
        assertEquals(CONTEXT_PATH + "/advisor/advice?adviceUpdated=1", updateState.redirectedTo);
        assertEquals(List.of("updateAdvice"), a2.calls);
        assertEquals(7, a2.lastAdviceId);

        RecordingAdviceService a3 = new RecordingAdviceService();
        MockHttpState deleteState = authenticatedState(adv, "POST");
        deleteState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        deleteState.params.put("action", "deleteAdvice");
        deleteState.params.put("adviceId", "7");
        new AdvisorServlet(a3, new RecordingInteractionService()).doPost(deleteState.requestProxy(), deleteState.responseProxy());
        assertEquals(HttpServletResponse.SC_FOUND, deleteState.status);
        assertEquals(CONTEXT_PATH + "/advisor/advice?adviceDeleted=1", deleteState.redirectedTo);
        assertEquals(List.of("deleteAdvice"), a3.calls);
        assertEquals(7, a3.lastAdviceId);

        RecordingInteractionService i4 = new RecordingInteractionService();
        MockHttpState msgState = authenticatedState(adv, "POST");
        msgState.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        msgState.params.put("action", "sendInteraction");
        msgState.params.put("targetUserId", "20");
        msgState.params.put("message", "Follow up");
        new AdvisorServlet(new RecordingAdviceService(), i4).doPost(msgState.requestProxy(), msgState.responseProxy());
        assertEquals(HttpServletResponse.SC_FOUND, msgState.status);
        assertEquals(CONTEXT_PATH + "/advisor/advice?messageSent=1&userId=20", msgState.redirectedTo);
        assertEquals(List.of("sendMessage"), i4.calls);
        assertEquals(20, i4.lastTargetUserId);
    }

    @Test
    void doPostRejectsMissingCsrfInvalidActionAndInvalidIds() throws Exception {
        FinancialAdvisor adv = advisorActor(5);

        for (String action : List.of("createAdvice", "updateAdvice", "deleteAdvice", "sendInteraction")) {
            RecordingAdviceService a = new RecordingAdviceService();
            RecordingInteractionService i = new RecordingInteractionService();
            MockHttpState noCsrf = authenticatedState(adv, "POST");
            noCsrf.params.put("action", action);
            new AdvisorServlet(a, i).doPost(noCsrf.requestProxy(), noCsrf.responseProxy());
            assertEquals(HttpServletResponse.SC_FORBIDDEN, noCsrf.status);
            assertTrue(a.calls.isEmpty());
            assertTrue(i.calls.isEmpty());
            assertNull(noCsrf.redirectedTo);
        }

        MockHttpState badAction = authenticatedState(adv, "POST");
        badAction.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badAction.params.put("action", "bogus");
        new AdvisorServlet(new RecordingAdviceService(), new RecordingInteractionService())
                .doPost(badAction.requestProxy(), badAction.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badAction.status);

        MockHttpState badId = authenticatedState(adv, "POST");
        badId.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        badId.params.put("action", "createAdvice");
        badId.params.put("targetUserId", "0");
        badId.params.put("message", "Hi");
        new AdvisorServlet(new RecordingAdviceService(), new RecordingInteractionService())
                .doPost(badId.requestProxy(), badId.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badId.status);

        MockHttpState badGetUser = authenticatedState(adv, "GET");
        badGetUser.params.put("userId", "abc");
        new AdvisorServlet(new RecordingAdviceService(), new RecordingInteractionService())
                .doGet(badGetUser.requestProxy(), badGetUser.responseProxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badGetUser.status);
    }

    @Test
    void handlesUnauthorizedAndDataAccessExceptionsSafelyWithoutLeakingSql() throws Exception {
        FinancialAdvisor adv = advisorActor(5);

        RecordingAdviceService unauthSvc = new RecordingAdviceService();
        unauthSvc.mutationToThrow = new UnauthorizedAccessException("Not yours");
        MockHttpState unauthPost = authenticatedState(adv, "POST");
        unauthPost.params.put(CsrfTokenManager.FORM_PARAM, "valid-csrf-token");
        unauthPost.params.put("action", "deleteAdvice");
        unauthPost.params.put("adviceId", "99");
        new AdvisorServlet(unauthSvc, new RecordingInteractionService())
                .doPost(unauthPost.requestProxy(), unauthPost.responseProxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, unauthPost.status);

        RecordingAdviceService sqlSvc = new RecordingAdviceService();
        sqlSvc.toThrow = new DataAccessException("SELECT * FROM advice WHERE secret_sql_fail", new RuntimeException("SQL"));
        MockHttpState sqlGet = authenticatedState(adv, "GET");
        new AdvisorServlet(sqlSvc, new RecordingInteractionService())
                .doGet(sqlGet.requestProxy(), sqlGet.responseProxy());
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, sqlGet.status);
        assertFalse(sqlGet.errorMessage.contains("SELECT"));
        assertFalse(sqlGet.errorMessage.contains("secret_sql_fail"));
    }

    @Test
    void advisorJspEscapesDynamicOutputAndIncludesCsrfOnEveryPostForm() throws Exception {
        String jsp = Files.readString(Path.of("src/main/webapp/WEB-INF/views/advisor/advice.jsp"));
        assertTrue(jsp.contains("HtmlEscaper.escape(a.getMessage())"));
        assertTrue(jsp.contains("HtmlEscaper.escape(item.getMessage())"));
        assertFalse(jsp.contains("passwordHash"));
        long postForms = jsp.lines().filter(l -> l.contains("method=\"post\"")).count();
        long csrfInputs = jsp.lines().filter(l -> l.contains("name=\"_csrf\"")).count();
        assertEquals(3, postForms);
        assertEquals(3, csrfInputs);
    }
}
