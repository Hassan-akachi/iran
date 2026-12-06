package com.iran.auth;

import com.iran.auth.AuthDtos.UserResponse;
import com.iran.common.UnauthorizedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** "Who am I?" — the app calls this after login, and to check a saved token still works. */
@RestController
public class MeController {

    private final UserRepository users;

    public MeController(UserRepository users) {
        this.users = users;
    }

    @GetMapping("/api/v1/me")
    public UserResponse me() {
        return users.findById(CurrentUser.id())
                .map(UserResponse::from)
                .orElseThrow(() -> new UnauthorizedException("Account no longer exists"));
    }
}
