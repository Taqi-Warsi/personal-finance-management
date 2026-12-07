package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.Advice;
import com.pfm.model.AppUser;
import com.pfm.model.Role;
import com.pfm.service.AdviceService;
import com.pfm.web.filter.AuthenticationFilter;
import com.pfm.web.security.CsrfTokenManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * Thin MVC controller for authenticated {@link Role#USER} read-only viewing of advisor-provided advice.
 */
@WebServlet(name = "UserAdviceServlet", urlPatterns = {"/user/advice"})
public class UserAdviceServlet extends HttpServlet {

    private static final String ADVICE_VIEW = "/WEB-INF/views/user/advice.jsp";

    private final AdviceService adviceService;

    public UserAdviceServlet() {
        this(new AdviceService());
    }

    public UserAdviceServlet(AdviceService adviceService) {
        this.adviceService = Objects.requireNonNull(adviceService, "adviceService must not be null");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        AppUser actor = requireUserActor(req, resp);
        if (actor == null) {
            return;
        }

        final List<Advice> adviceList;
        try {
            adviceList = adviceService.getAdviceForUser(actor);
        } catch (UnauthorizedAccessException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return;
        } catch (DataAccessException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load advice right now.");
            return;
        } catch (RuntimeException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load advice right now.");
            return;
        }

        req.setAttribute("adviceList", adviceList);
        attachCsrfToken(req);
        req.getRequestDispatcher(ADVICE_VIEW).forward(req, resp);
    }

    private static AppUser requireUserActor(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Object rawActor = req.getAttribute(AuthenticationFilter.REQUEST_ACTOR_ATTR);
        if (!(rawActor instanceof AppUser actor) || actor.getRole() != Role.USER) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied.");
            return null;
        }
        return actor;
    }

    private static void attachCsrfToken(HttpServletRequest req) {
        HttpSession session = req.getSession(true);
        req.setAttribute(CsrfTokenManager.REQUEST_TOKEN_ATTR, CsrfTokenManager.getOrCreateToken(session));
    }
}
