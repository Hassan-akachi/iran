package com.iran.auth;

import com.iran.common.UnauthorizedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

/**
 * The id of the logged-in user, read from the validated JWT.
 * Our tokens put the user id in the standard "sub" (subject) claim, which Spring returns as getName().
 */
public final class CurrentUser {

    private CurrentUser() {}

    public static UUID id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new UnauthorizedException("Log in first");
        }
        return UUID.fromString(auth.getName());
    }
}
