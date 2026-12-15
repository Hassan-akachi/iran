package com.iran.legal;

import com.iran.auth.AuthDtos.UserResponse;
import com.iran.auth.CurrentUser;
import com.iran.auth.UserRepository;
import com.iran.common.DomainRuleException;
import com.iran.common.UnauthorizedException;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;

/**
 * Privacy Policy and Terms: public pages for browsers and app stores, the Markdown for the app,
 * and the user's acceptance and health-data consent.
 */
@RestController
public class LegalController {

    private final UserRepository users;

    public LegalController(UserRepository users) {
        this.users = users;
    }

    public record LegalResponse(String version, String privacyPolicy, String termsOfUse,
                                String privacyUrl, String termsUrl) {}

    public record AcceptRequest(String version) {}

    public record HealthConsentRequest(Boolean consent) {}

    /** Public: what the sign-up screen shows behind its links. */
    @GetMapping("/api/v1/legal")
    public LegalResponse documents() {
        return new LegalResponse(LegalDocs.VERSION, LegalDocs.privacyMarkdown(), LegalDocs.termsMarkdown(),
                "/legal/privacy", "/legal/terms");
    }

    /** Public web pages, e.g. the privacy policy URL that Google Play and the App Store ask for. */
    @GetMapping(value = "/legal/privacy", produces = MediaType.TEXT_HTML_VALUE)
    public String privacyPage() {
        return LegalDocs.toHtml("Privacy Policy", LegalDocs.privacyMarkdown());
    }

    @GetMapping(value = "/legal/terms", produces = MediaType.TEXT_HTML_VALUE)
    public String termsPage() {
        return LegalDocs.toHtml("Terms of Use", LegalDocs.termsMarkdown());
    }

    /**
     * Google Play asks for a web page explaining how to delete an account, reachable even after
     * the app is uninstalled.
     */
    @GetMapping(value = "/legal/delete-account", produces = MediaType.TEXT_HTML_VALUE)
    public String deleteAccountPage() {
        return LegalDocs.toHtml("Delete your account", """
                # Delete your Ìran account

                **In the app:** open Settings, then **Delete my account**. Enter your password and type DELETE to confirm. Your account is deleted straight away.

                **Without the app:** email **[privacy@your-domain]** from the address you signed up with, and we will delete the account within **[30] days**.

                ## What is deleted

                - Your account, sign-in details, devices, notifications and settings
                - Memories, events and health records you created, and their photos, videos and voice notes
                - Health records on your own profile, whoever wrote them
                - Families where you were the only member, with everything in them

                ## What stays

                - Your profile on each family tree stays, no longer linked to any account, because relatives built the tree together. A family admin can edit or remove it, or you can ask us to.
                - Families with other members continue. If you were the Owner, the longest-serving admin (or member) becomes the Owner.
                - Backups are overwritten within **[35] days**.
                """);
    }

    /** Accept the current version (shown after login when the Terms or Privacy Policy changed). */
    @PostMapping("/api/v1/me/legal/accept")
    @Transactional
    public UserResponse accept(@RequestBody AcceptRequest req) {
        if (req == null || !LegalDocs.VERSION.equals(req.version())) {
            throw new DomainRuleException("The Terms have been updated. Reload and review the latest version.");
        }
        var u = users.findById(CurrentUser.id()).orElseThrow(() -> new UnauthorizedException("Account no longer exists"));
        u.setTermsVersion(LegalDocs.VERSION);
        u.setTermsAcceptedAt(OffsetDateTime.now());
        return UserResponse.from(u);
    }

    /**
     * Explicit consent for health information (sensitive personal data). false withdraws it:
     * existing records stay until the user deletes them, but no new ones can be added.
     */
    @PutMapping("/api/v1/me/legal/health-consent")
    @Transactional
    public UserResponse healthConsent(@RequestBody HealthConsentRequest req) {
        var u = users.findById(CurrentUser.id()).orElseThrow(() -> new UnauthorizedException("Account no longer exists"));
        u.setHealthConsentAt(req != null && Boolean.TRUE.equals(req.consent()) ? OffsetDateTime.now() : null);
        return UserResponse.from(u);
    }
}
