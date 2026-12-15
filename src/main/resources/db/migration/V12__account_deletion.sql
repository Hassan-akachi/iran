-- V12: deleting an account ("right to erasure", and a Google Play requirement).
-- Most tables already remove a user's rows with ON DELETE CASCADE. Two did not:
--   health_records.created_by       → CASCADE: health information they wrote is erased with them
--   family_kinship_terms.updated_by → SET NULL: the family keeps its words, just not who typed them
ALTER TABLE health_records
    DROP CONSTRAINT health_records_created_by_fkey,
    ADD CONSTRAINT health_records_created_by_fkey FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE family_kinship_terms
    ALTER COLUMN updated_by DROP NOT NULL,
    DROP CONSTRAINT family_kinship_terms_updated_by_fkey,
    ADD CONSTRAINT family_kinship_terms_updated_by_fkey FOREIGN KEY (updated_by) REFERENCES users(id) ON DELETE SET NULL;

-- Evidence that deletion requests are honoured, with no personal data: only when and how much.
CREATE TABLE account_deletions (
    id                    UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    deleted_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    families_deleted      INT          NOT NULL DEFAULT 0,
    families_handed_over  INT          NOT NULL DEFAULT 0,
    media_files           INT          NOT NULL DEFAULT 0
);
