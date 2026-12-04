package com.pfm.web.servlet;

import com.pfm.exception.DataAccessException;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.service.AuthenticationService;
import com.pfm.web.security.CsrfTokenManager;
import com.pfm.web.security.SessionActorResolver;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Handles public user registration, credential login, and session-invalidating logout.
 */
@WebServlet(name = "AuthenticationServlet", urlPatterns = {"/login", "/register", "/logout"})
public class AuthenticationServlet extends HttpServlet {

    private static final String LOGIN_VIEW = "/WEB-INF/views/auth/login.jsp";
    private static final String REGISTER_VIEW = "/WEB-INF/views/auth/register.jsp";
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 150;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 1024;
    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    private final AuthenticationService authService;

    public AuthenticationServlet() {
        this(new AuthenticationService());
    }

    public AuthenticationServlet(AuthenticationService authService) {
        this.authService = Objects.requireNonNull(authService, "authService must not be null");
    }

    @Override
    public void init() throws ServletException {
        super.init();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String path = req.getServletPath();
        if ("/logout".equals(path)) {
            resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Logout requires POST");
            return;
        }

        HttpSession session = req.getSession(true);
        req.setAttribute(CsrfTokenManager.REQUEST_TOKEN_ATTR, CsrfTokenManager.getOrCreateToken(session));

        if ("/login".equals(path)) {
            if ("1".equals(req.getParameter("registered"))) {
                req.setAttribute("successMessage", "Account created successfully. Please log in.");
            } else if ("1".equals(req.getParameter("loggedOut"))) {
                req.setAttribute("successMessage", "You have been logged out.");
            }
            req.getRequestDispatcher(LOGIN_VIEW).forward(req, resp);
            return;
        }

        if ("/register".equals(path)) {
            req.getRequestDispatcher(REGISTER_VIEW).forward(req, resp);
            return;
        }

        resp.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!CsrfTokenManager.isValid(req)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token");
            return;
        }

        String path = req.getServletPath();
        if ("/login".equals(path)) {
            handleLogin(req, resp);
            return;
        }
        if ("/register".equals(path)) {
            handleRegister(req, resp);
            return;
        }
        if ("/logout".equals(path)) {
            handleLogout(req, resp);
            return;
        }

        resp.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String email = req.getParameter("email");
        String password = req.getParameter("password");
        String trimmedEmail = email == null ? "" : email.trim();

        if (trimmedEmail.isEmpty() || password == null || password.isBlank()) {
            forwardWithError(req, resp, LOGIN_VIEW, HttpServletResponse.SC_BAD_REQUEST,
                    "Email and password are required.", null, trimmedEmail);
            return;
        }

        try {
            AppUser authenticated = authService.authenticate(trimmedEmail, password);
            HttpSession session = req.getSession(true);
            req.changeSessionId();
            session.setAttribute(SessionActorResolver.SESSION_USER_ID, authenticated.getId());
            CsrfTokenManager.rotateToken(session);
            resp.sendRedirect(req.getContextPath() + "/");
        } catch (UnauthorizedAccessException | IllegalArgumentException e) {
            forwardWithError(req, resp, LOGIN_VIEW, HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid email or password", null, trimmedEmail);
        } catch (DataAccessException e) {
            forwardWithError(req, resp, LOGIN_VIEW, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to process login right now. Please try again later.", null, trimmedEmail);
        }
    }

    private void handleRegister(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String rawName = req.getParameter("name");
        String rawEmail = req.getParameter("email");
        String password = req.getParameter("password");

        String trimmedName = rawName == null ? "" : rawName.trim();
        String trimmedEmail = rawEmail == null ? "" : rawEmail.trim();

        String validationError = validateRegistrationInput(trimmedName, trimmedEmail, password);
        if (validationError != null) {
            forwardWithError(req, resp, REGISTER_VIEW, HttpServletResponse.SC_BAD_REQUEST,
                    validationError, trimmedName, trimmedEmail);
            return;
        }

        try {
            authService.register(trimmedName, trimmedEmail, password);
            resp.sendRedirect(req.getContextPath() + "/login?registered=1");
        } catch (IllegalArgumentException e) {
            forwardWithError(req, resp, REGISTER_VIEW, HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage(), trimmedName, trimmedEmail);
        } catch (DataAccessException e) {
            if (isDuplicateKey(e)) {
                forwardWithError(req, resp, REGISTER_VIEW, HttpServletResponse.SC_CONFLICT,
                        "An account with that email already exists.", trimmedName, trimmedEmail);
            } else {
                forwardWithError(req, resp, REGISTER_VIEW, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Unable to complete registration right now. Please try again later.",
                        trimmedName, trimmedEmail);
            }
        }
    }

    private void handleLogout(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        resp.sendRedirect(req.getContextPath() + "/login?loggedOut=1");
    }

    private static void forwardWithError(
            HttpServletRequest req,
            HttpServletResponse resp,
            String view,
            int statusCode,
            String errorMessage,
            String preservedName,
            String preservedEmail
    ) throws ServletException, IOException {
        resp.setStatus(statusCode);
        HttpSession session = req.getSession(true);
        req.setAttribute(CsrfTokenManager.REQUEST_TOKEN_ATTR, CsrfTokenManager.getOrCreateToken(session));
        req.setAttribute("errorMessage", errorMessage);
        if (preservedName != null) {
            req.setAttribute("name", preservedName);
        }
        if (preservedEmail != null) {
            req.setAttribute("email", preservedEmail);
        }
        req.getRequestDispatcher(view).forward(req, resp);
    }

    private static String validateRegistrationInput(String name, String email, String password) {
        if (name.isEmpty()) {
            return "Name is required.";
        }
        if (name.length() > MAX_NAME_LENGTH) {
            return "Name cannot exceed " + MAX_NAME_LENGTH + " characters.";
        }
        if (email.isEmpty()) {
            return "Email is required.";
        }
        if (email.length() > MAX_EMAIL_LENGTH) {
            return "Email cannot exceed " + MAX_EMAIL_LENGTH + " characters.";
        }
        int atIndex = email.indexOf('@');
        if (atIndex <= 0 || atIndex == email.length() - 1 || email.indexOf('@', atIndex + 1) >= 0) {
            return "Please enter a valid email address.";
        }
        if (password == null || password.isBlank()) {
            return "Password is required.";
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            return "Password must be at least " + MIN_PASSWORD_LENGTH + " characters.";
        }
        if (password.length() > MAX_PASSWORD_LENGTH) {
            return "Password exceeds maximum allowed length.";
        }
        return null;
    }

    private static boolean isDuplicateKey(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getErrorCode() == MYSQL_DUPLICATE_ENTRY) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void destroy() {
        super.destroy();
    }
}
