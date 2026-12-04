package com.pfm.service;

import com.pfm.dao.UserDao;
import com.pfm.exception.UnauthorizedAccessException;
import com.pfm.model.AppUser;
import com.pfm.model.Role;

import java.sql.Connection;

public final class AccessControl {

    private AccessControl() {}

    // Polymorphism in action: each role's getPermissions() decides the outcome
    public static void require(AppUser user, String permission) {
        if (user == null) {
            throw new UnauthorizedAccessException("Authenticated user is required");
        }
        if (permission == null || permission.isBlank()) {
            throw new IllegalArgumentException("Permission is required");
        }
        if (!user.getPermissions().contains(permission)) {
            throw new UnauthorizedAccessException(user.getRole() + " '" + user.getName()
                    + "' lacks permission " + permission);
        }
    }

    /**
     * Verifies non-null actor, optional permission, expected role, and positive user ID.
     */
    public static int requireActor(AppUser actor, Role expectedRole, String permission) {
        if (permission != null) {
            require(actor, permission);
        } else if (actor == null) {
            throw new UnauthorizedAccessException("Authenticated user is required");
        }
        if (actor.getRole() != expectedRole) {
            throw new UnauthorizedAccessException(
                    "Role " + expectedRole + " is required, but was " + actor.getRole());
        }
        if (actor.getId() <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        return actor.getId();
    }

    /**
     * Verifies against the database that an actor account exists with the expected persisted role.
     */
    public static AppUser verifyPersistedActor(
            UserDao userDao,
            Connection conn,
            int actorId,
            Role expectedRole
    ) {
        AppUser persisted = userDao.findById(conn, actorId);
        if (persisted == null || persisted.getRole() != expectedRole) {
            throw new UnauthorizedAccessException(
                    "Authenticated " + expectedRole + " account " + actorId + " is not valid");
        }
        return persisted;
    }

    /**
     * Verifies against the database that a target participant account exists with the expected role.
     */
    public static AppUser verifyPersistedTarget(
            UserDao userDao,
            Connection conn,
            int targetUserId,
            Role expectedRole,
            String label
    ) {
        if (targetUserId <= 0) {
            throw new IllegalArgumentException(label + " ID must be positive");
        }
        AppUser target = userDao.findById(conn, targetUserId);
        if (target == null || target.getRole() != expectedRole) {
            throw new IllegalArgumentException(
                    label + " " + targetUserId + " must be an existing " + expectedRole + " account");
        }
        return target;
    }
}