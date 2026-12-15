package com.iran.mail;

import com.iran.auth.UserRepository;
import com.iran.mail.Unsubscribe.Kind;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * GET shows a page with a button; only POST unsubscribes. Mail scanners and link previews open
 * every link in an email (GET), and they mustn't unsubscribe people by accident. Gmail's
 * one-click button sends the POST directly (RFC 8058).
 */
@RestController
public class UnsubscribeController {

    private final Unsubscribe unsubscribe;
    private final UserRepository users;

    public UnsubscribeController(Unsubscribe unsubscribe, UserRepository users) {
        this.unsubscribe = unsubscribe;
        this.users = users;
    }

    @GetMapping(value = "/email/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> confirm(@RequestParam("u") UUID user, @RequestParam("k") String k, @RequestParam("s") String s) {
        Kind kind = kind(k);
        if (kind == null || !unsubscribe.verify(user, kind, s)) return page(400, "This link isn't valid.", null);
        String what = kind == Kind.DIGEST ? "the weekly family digest" : "email reminders";
        String form = "<form method=\"post\"><button style=\"background:#1E2A5A;color:#fff;border:0;padding:12px 20px;"
                + "border-radius:8px;font-size:16px\">Stop " + what + "</button></form>"
                + "<p style=\"color:#737A88\">You can turn it back on any time in the app: Settings → Reminders.</p>";
        return page(200, "Stop " + what + "?", form);
    }

    @PostMapping(value = "/email/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    @Transactional
    public ResponseEntity<String> unsubscribe(@RequestParam("u") UUID user, @RequestParam("k") String k, @RequestParam("s") String s) {
        Kind kind = kind(k);
        if (kind == null || !unsubscribe.verify(user, kind, s)) return page(400, "This link isn't valid.", null);
        users.findById(user).ifPresent(u -> {
            if (kind == Kind.DIGEST) u.setWeeklyDigest(false);
            else u.setEmailReminders(false);
        });
        return page(200, "Done. You won't get " + (kind == Kind.DIGEST ? "the weekly digest" : "email reminders") + " any more.", null);
    }

    private static Kind kind(String k) {
        return switch (k == null ? "" : k) {
            case "digest" -> Kind.DIGEST;
            case "reminders" -> Kind.REMINDERS;
            default -> null;
        };
    }

    private static ResponseEntity<String> page(int status, String title, String extra) {
        String html = "<!doctype html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<title>Ìran</title></head><body style=\"font-family:Georgia,serif;background:#FBF8F2;color:#2A2D35;"
                + "max-width:520px;margin:48px auto;padding:0 20px\"><p style=\"color:#A8741A;letter-spacing:2px;"
                + "font-family:Arial,sans-serif;font-size:12px\">ÌRAN</p><h1 style=\"font-size:24px;color:#1E2A5A\">"
                + EmailTemplates.esc(title) + "</h1>" + (extra == null ? "" : extra) + "</body></html>";
        return ResponseEntity.status(status).contentType(MediaType.TEXT_HTML).body(html);
    }
}
