package com.pfm.web.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Generates, rotates, and validates per-session CSRF tokens using constant-time comparison.
 */
public final class CsrfTokenManager {

    public static final String SESSION_TOKEN_ATTR = "csrfToken";
    public static final String REQUEST_TOKEN_ATTR = "csrfToken";
    public static final String FORM_PARAM = "_csrf";

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private CsrfTokenManager() {
    }

    public static String getOrCreateToken(HttpSession session) {
        if (session == null) {
            throw new IllegalArgumentException("HttpSession is required");
        }
        Object existing = session.getAttribute(SESSION_TOKEN_ATTR);
        if (existing instanceof String token && !token.isBlank()) {
            return token;
        }
        return rotateToken(session);
    }

    public static String rotateToken(HttpSession session) {
        if (session == null) {
            throw new IllegalArgumentException("HttpSession is required");
        }
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(SESSION_TOKEN_ATTR, token);
        return token;
    }

    public static boolean isValid(HttpServletRequest req) {
        if (req == null) {
            return false;
        }
        HttpSession session = req.getSession(false);
        if (session == null) {
            return false;
        }
        Object expectedObj = session.getAttribute(SESSION_TOKEN_ATTR);
        String submitted = req.getParameter(FORM_PARAM);
        if (!(expectedObj instanceof String expected) || expected.isBlank()
                || submitted == null || submitted.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                submitted.getBytes(StandardCharsets.UTF_8));
    }
}
