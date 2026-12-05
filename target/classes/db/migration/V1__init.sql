-- V1: the core schema. Flyway runs each V<n>__*.sql file once, in order, and records it.
-- Never edit a migration that has already run; add V3, V4... instead.

CREATE TABLE families (
    id          UUID PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE persons (
    id              UUID PRIMARY KEY,
    family_id       UUID         NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    first_name      VARCHAR(80)  NOT NULL,
    last_name       VARCHAR(80),
    maiden_name     VARCHAR(80),
    preferred_name  VARCHAR(80),
    gender          VARCHAR(10)  NOT NULL DEFAULT 'UNKNOWN'
                    CHECK (gender IN ('MALE', 'FEMALE', 'UNKNOWN')),
    birth_date      DATE,
    death_date      DATE,
    hometown        VARCHAR(120),
    occupation      VARCHAR(120),
    name_meaning    VARCHAR(200),
    version         INT          NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (death_date IS NULL OR birth_date IS NULL OR death_date >= birth_date)
);

CREATE TABLE relationships (
    id              UUID PRIMARY KEY,
    family_id       UUID        NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    from_person_id  UUID        NOT NULL REFERENCES persons(id)  ON DELETE CASCADE,
    to_person_id    UUID        NOT NULL REFERENCES persons(id)  ON DELETE CASCADE,
    type            VARCHAR(20) NOT NULL CHECK (type IN ('PARENT_OF', 'SPOUSE_OF')),
    start_date      DATE,
    end_date        DATE,
    CHECK (from_person_id <> to_person_id),
    UNIQUE (from_person_id, to_person_id, type)
);

-- Indexes for the queries we actually run (roadmap Phase 2: measure these with EXPLAIN ANALYZE).
CREATE INDEX idx_persons_family        ON persons (family_id);
CREATE INDEX idx_relationships_family  ON relationships (family_id);
CREATE INDEX idx_relationships_from    ON relationships (from_person_id);
CREATE INDEX idx_relationships_to      ON relationships (to_person_id);
