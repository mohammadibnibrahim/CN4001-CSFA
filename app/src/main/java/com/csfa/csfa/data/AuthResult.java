package com.csfa.csfa.data;

import com.csfa.csfa.model.User;

public class AuthResult {

    public enum Status { SUCCESS, INVALID, LOCKED }

    public final Status status;
    public final User user;
    public final long lockRemainingMs;

    private AuthResult(Status status, User user, long lockRemainingMs) {
        this.status = status;
        this.user = user;
        this.lockRemainingMs = lockRemainingMs;
    }

    public static AuthResult success(User u) { return new AuthResult(Status.SUCCESS, u, 0); }
    public static AuthResult invalid() { return new AuthResult(Status.INVALID, null, 0); }
    public static AuthResult locked(long ms) { return new AuthResult(Status.LOCKED, null, ms); }
}
