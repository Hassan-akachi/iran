-- V8: health history, with privacy on every record.
--
-- Who can READ a record is decided by its visibility, not by family role:
--   ONLY_ME       the person themself (the account that claimed the profile) and whoever wrote it
--   CLOSE_FAMILY  + parents, children, siblings, spouses, grandparents, grandchildren
--   FAMILY        + every member of the family
-- An ADMIN can rename the family, but can't read your ONLY_ME allergy. See HealthRules.java.

CREATE TABLE health_records (
    id           UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id    UUID          NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    person_id    UUID          NOT NULL REFERENCES persons(id)  ON DELETE CASCADE,
    category     VARCHAR(16)   NOT NULL
                 CHECK (category IN ('CONDITION','ALLERGY','MEDICATION','SURGERY','GENOTYPE','BLOOD_GROUP','CAUSE_OF_DEATH','NOTE')),
    name         VARCHAR(120)  NOT NULL CHECK (length(trim(name)) > 0),
    details      VARCHAR(2000),
    since_year   INT           CHECK (since_year BETWEEN 1800 AND 2200),
    hereditary   BOOLEAN       NOT NULL DEFAULT FALSE,
    visibility   VARCHAR(12)   NOT NULL DEFAULT 'CLOSE_FAMILY'
                 CHECK (visibility IN ('ONLY_ME','CLOSE_FAMILY','FAMILY')),
    created_by   UUID          NOT NULL REFERENCES users(id),
    version      INT           NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- The two fixed lab values have a fixed set of answers.
    CONSTRAINT ck_genotype    CHECK (category <> 'GENOTYPE'    OR name IN ('AA','AS','AC','SS','SC','CC')),
    CONSTRAINT ck_blood_group CHECK (category <> 'BLOOD_GROUP' OR name IN ('O+','O-','A+','A-','B+','B-','AB+','AB-'))
);

-- Loading one person's records, and all records of a family for "family patterns".
CREATE INDEX ix_health_person ON health_records (person_id);
CREATE INDEX ix_health_family_category ON health_records (family_id, category);

-- A person has at most one genotype and one blood group (a partial unique index).
CREATE UNIQUE INDEX ux_health_single_value ON health_records (person_id, category)
    WHERE category IN ('GENOTYPE', 'BLOOD_GROUP');

-- Demo data for the Ògúnlèyé family, written by the demo account (Tolu).
INSERT INTO health_records (family_id, person_id, category, name, details, since_year, hereditary, visibility, created_by) VALUES
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000001', 'CONDITION',      'Hypertension',    'Managed with diet and medication from his 50s.', 1980, TRUE,  'FAMILY',       '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000001', 'CAUSE_OF_DEATH', 'Stroke',          NULL,                                                NULL, FALSE, 'FAMILY',       '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000002', 'CONDITION',      'Type 2 diabetes', NULL,                                                1995, TRUE,  'FAMILY',       '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000003', 'CONDITION',      'Hypertension',    NULL,                                                2005, TRUE,  'FAMILY',       '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000003', 'GENOTYPE',       'AA',              NULL,                                                NULL, FALSE, 'FAMILY',       '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000007', 'CONDITION',      'Hypertension',    NULL,                                                2010, TRUE,  'FAMILY',       '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000007', 'CAUSE_OF_DEATH', 'Heart attack',    NULL,                                                NULL, FALSE, 'FAMILY',       '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000008', 'GENOTYPE',       'AS',              NULL,                                                NULL, FALSE, 'CLOSE_FAMILY', '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000008', 'BLOOD_GROUP',    'O+',              NULL,                                                NULL, FALSE, 'FAMILY',       '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000008', 'ALLERGY',        'Penicillin',      'Rash and swelling. Tell any doctor before treatment.', NULL, FALSE, 'ONLY_ME', '22222222-2222-2222-2222-222222222222'),
('11111111-1111-1111-1111-111111111111', 'a0000000-0000-0000-0000-000000000009', 'GENOTYPE',       'AS',              NULL,                                                NULL, FALSE, 'CLOSE_FAMILY', '22222222-2222-2222-2222-222222222222');
