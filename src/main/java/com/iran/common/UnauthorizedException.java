package com.iran.common;

/** Wrong email/password, or an invalid refresh token. Mapped to HTTP 401. */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
