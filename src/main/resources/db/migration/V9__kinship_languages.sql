-- V9: relationship words in Yorùbá, Igbo, Hausa, French and Arabic.
-- Each user picks the language they want relationship words in; each family may replace any
-- default word (usage differs between towns and families). See KinshipTerms.java.

ALTER TABLE users
    ADD COLUMN kinship_language VARCHAR(2) NOT NULL DEFAULT 'EN'
        CHECK (kinship_language IN ('EN','YO','IG','HA','FR','AR'));

CREATE TABLE family_kinship_terms (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id   UUID         NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    lang        VARCHAR(2)   NOT NULL CHECK (lang IN ('YO','IG','HA','FR','AR')),
    term_key    VARCHAR(40)  NOT NULL,
    term        VARCHAR(60)  NOT NULL CHECK (length(trim(term)) > 0),
    updated_by  UUID         NOT NULL REFERENCES users(id),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_family_term UNIQUE (family_id, lang, term_key)
);

-- The demo family is Yorùbá: show the relationship words in Yorùbá for the demo account.
UPDATE users SET kinship_language = 'YO' WHERE email = 'demo@iran.app';
