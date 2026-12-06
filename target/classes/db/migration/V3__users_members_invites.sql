-- V3: accounts, family membership with roles, invites, refresh tokens.

CREATE TABLE users (
    id             UUID PRIMARY KEY,
    email          VARCHAR(254) NOT NULL UNIQUE,   -- always stored lower-case
    password_hash  VARCHAR(100) NOT NULL,          -- BCrypt hash, never the password
    display_name   VARCHAR(120) NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Which user belongs to which family, with what role, and (optionally) which person on the tree they are.
CREATE TABLE family_members (
    id         UUID PRIMARY KEY,
    family_id  UUID        NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES users(id)    ON DELETE CASCADE,
    person_id  UUID                 REFERENCES persons(id)  ON DELETE SET NULL,
    role       VARCHAR(20) NOT NULL CHECK (role IN ('OWNER', 'ADMIN', 'EDITOR', 'CONTRIBUTOR', 'VIEWER')),
    joined_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (family_id, user_id),     -- one membership per user per family
    UNIQUE (family_id, person_id)    -- a person on the tree can be claimed by one account only
);
CREATE INDEX idx_family_members_user ON family_members (user_id);

CREATE TABLE invites (
    id          UUID PRIMARY KEY,
    family_id   UUID        NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    code        VARCHAR(16) NOT NULL UNIQUE,
    role        VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN', 'EDITOR', 'CONTRIBUTOR', 'VIEWER')),
    person_id   UUID                 REFERENCES persons(id) ON DELETE SET NULL,  -- "this invite is for Aunt Bisi"
    created_by  UUID        NOT NULL REFERENCES users(id)   ON DELETE CASCADE,
    expires_at  TIMESTAMPTZ NOT NULL,
    max_uses    INT         NOT NULL DEFAULT 1 CHECK (max_uses BETWEEN 1 AND 50),
    uses        INT         NOT NULL DEFAULT 0 CHECK (uses >= 0),
    revoked     BOOLEAN     NOT NULL DEFAULT false,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_invites_family ON invites (family_id);

-- We store only a SHA-256 hash of each refresh token, so a database leak can't be used to log in.
CREATE TABLE refresh_tokens (
    id          UUID PRIMARY KEY,
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);

-- Demo account for the live demo: demo@iran.app / Ogunleye2026!
-- OWNER of the Ogunleye family, linked to Tolulope on the tree.
INSERT INTO users (id, email, password_hash, display_name) VALUES
('22222222-2222-2222-2222-222222222222', 'demo@iran.app',
 '$2a$10$uXS08Ktae7FuUiSDGX9ece4Yt81GLyuObPDQ.P9apPy2B3.9x//oq', 'Tolulope Ogunleye');

INSERT INTO family_members (id, family_id, user_id, person_id, role) VALUES
('33333333-3333-3333-3333-333333333333', '11111111-1111-1111-1111-111111111111',
 '22222222-2222-2222-2222-222222222222', 'a0000000-0000-0000-0000-000000000008', 'OWNER');
