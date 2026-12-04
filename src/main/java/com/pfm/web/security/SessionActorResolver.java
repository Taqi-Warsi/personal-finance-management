package com.pfm.web.security;

import com.pfm.dao.UserDao;
import com.pfm.model.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.Objects;

/**
 * Resolves the persisted {@link AppUser} for an existing {@link HttpSession}
 * using only the stored {@code authUserId} integer attribute.
 */
public class SessionActorResolver {

    public static final String SESSION_USER_ID = "authUserId";

    private final UserDao userDao;

    public SessionActorResolver() {
        this(new UserDao());
    }

    public SessionActorResolver(UserDao userDao) {
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
    }

    /**
     * Returns the persisted {@link AppUser} for the current session, or {@code null}
     * if unauthenticated or if the stored identity is invalid or no longer exists.
     * Database errors propagate so callers do not invalidate valid sessions during outages.
     */
    public AppUser resolveAuthenticatedUser(HttpServletRequest req) {
        if (req == null) {
            return null;
        }
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object rawId = session.getAttribute(SESSION_USER_ID);
        if (rawId == null) {
            return null;
        }
        if (!(rawId instanceof Integer userId) || userId <= 0) {
            session.invalidate();
            return null;
        }

        AppUser persisted = userDao.findById(userId);
        if (persisted == null) {
            session.invalidate();
            return null;
        }
        return persisted;
    }
}
