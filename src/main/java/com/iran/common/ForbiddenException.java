package com.iran.common;

/** Logged in, but your role is too low for this action. Mapped to HTTP 403. */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
