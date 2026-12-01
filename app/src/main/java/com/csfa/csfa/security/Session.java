package com.csfa.csfa.security;

import com.csfa.csfa.model.User;

public final class Session {

    static final long IDLE_TIMEOUT_MS = 15 * 60 * 1000L;

    private static User current;
    private static long lastActiveAt;

    private Session() {}

    public static synchronized void start(User user) {
        if (user == null || !User.isValidRole(user.getRole())) {
            end();
            return;
        }
        current = user;
        lastActiveAt = System.currentTimeMillis();
    }

    public static synchronized void end() {
        current = null;
        lastActiveAt = 0L;
    }

    public static synchronized void touch() {
        if (current != null && !isExpiredLocked(System.currentTimeMillis())) {
            lastActiveAt = System.currentTimeMillis();
        }
    }

    public static synchronized User current() {
        ensureActiveLocked();
        return current;
    }

    public static synchronized boolean isLoggedIn() {
        ensureActiveLocked();
        return current != null;
    }

    public static synchronized boolean isAdmin() {
        ensureActiveLocked();
        return current != null && current.isAdmin();
    }

    public static synchronized boolean isStudent() {
        ensureActiveLocked();
        return current != null && current.isStudent();
    }

    public static synchronized User requireLogin() {
        ensureActiveLocked();
        if (current == null) throw new SecurityException("Not logged in");
        lastActiveAt = System.currentTimeMillis();
        return current;
    }

    public static synchronized User requireAdmin() {
        User u = requireLogin();
        if (!u.isAdmin()) throw new SecurityException("Admin only");
        return u;
    }

    public static synchronized User requireStudent() {
        User u = requireLogin();
        if (!u.isStudent()) throw new SecurityException("Student only");
        return u;
    }

    private static void ensureActiveLocked() {
        if (current == null) return;
        if (isExpiredLocked(System.currentTimeMillis())) {
            end();
        }
    }

    private static boolean isExpiredLocked(long now) {
        return now - lastActiveAt > IDLE_TIMEOUT_MS || lastActiveAt - now > 60_000L;
    }

    static synchronized void expireForTest(long ageMs) {
        lastActiveAt = System.currentTimeMillis() - ageMs;
    }
}
