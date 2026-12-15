-- V11: Terms & Privacy acceptance, and explicit consent for health data.
--   terms_version / terms_accepted_at  which version of the Terms and Privacy Policy the user
--                                      accepted, and when. A new version makes the app ask again.
--   health_consent_at                  explicit consent to store health information (sensitive
--                                      personal data under the Nigeria Data Protection Act 2023).
--                                      NULL = not given or withdrawn.
ALTER TABLE users
    ADD COLUMN terms_version     VARCHAR(20),
    ADD COLUMN terms_accepted_at TIMESTAMPTZ,
    ADD COLUMN health_consent_at TIMESTAMPTZ;
