package com.iran.auth;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** A login account. Separate from Person: a person on the tree may have no account (e.g. a grandparent). */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    // ----- reminder settings (V7) -----

    @Column(name = "reminders_enabled", nullable = false)
    private boolean remindersEnabled = true;

    /** 0 = only on the day; N = also N days before. */
    @Column(name = "reminder_days_before", nullable = false)
    private int reminderDaysBefore = 1;

    /** Local hour to receive reminders (0-23). */
    @Column(name = "reminder_hour", nullable = false)
    private int reminderHour = 8;

    /** IANA zone, e.g. Africa/Lagos, Europe/London. Sent by the app. */
    @Column(name = "time_zone", nullable = false, length = 40)
    private String timeZone = "Africa/Lagos";

    /** Language for relationship words: EN, YO, IG, HA, FR or AR (see KinshipTerms). */
    @Column(name = "email_reminders", nullable = false)
    private boolean emailReminders = false;

    @Column(name = "weekly_digest", nullable = false)
    private boolean weeklyDigest = true;

    @Column(name = "kinship_language", nullable = false, length = 2)
    private String kinshipLanguage = "EN";

    /** Version of the Terms & Privacy Policy accepted (see LegalDocs.VERSION); null = never. */
    @Column(name = "terms_version", length = 20)
    private String termsVersion;

    @Column(name = "terms_accepted_at")
    private OffsetDateTime termsAcceptedAt;

    /** Explicit consent to store health information; null = not given or withdrawn. */
    @Column(name = "health_consent_at")
    private OffsetDateTime healthConsentAt;
}
