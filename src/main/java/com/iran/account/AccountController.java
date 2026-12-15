package com.iran.account;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Delete my account. POST (not DELETE) because it carries a body, which some clients drop on DELETE. */
@RestController
public class AccountController {

    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    public record DeleteRequest(String password, String confirm) {}

    @PostMapping("/api/v1/me/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestBody DeleteRequest req) {
        accounts.deleteMe(req.password(), req.confirm()); // files are deleted by background jobs
    }
}
