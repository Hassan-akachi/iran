-- V15: oríkì, remembrance pages (candles and tributes), and the family dues tracker.

ALTER TABLE persons ADD COLUMN oriki VARCHAR(3000);

-- ---------- Remembrance ----------
-- A tribute on a departed relative's page: a candle, with or without a message.
CREATE TABLE tributes (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id   UUID         NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    person_id   UUID         NOT NULL REFERENCES persons(id)  ON DELETE CASCADE,
    author_id   UUID         NOT NULL REFERENCES users(id)    ON DELETE CASCADE,
    message     VARCHAR(1000),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_tributes_person ON tributes (person_id, created_at DESC);

-- ---------- Dues ----------
-- Money is stored in minor units (kobo for NGN) as BIGINT: never floating point,
-- where 0.1 + 0.2 isn't 0.3.
CREATE TABLE dues (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id     UUID         NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    title         VARCHAR(120) NOT NULL,
    description   VARCHAR(1000),
    amount_minor  BIGINT       NOT NULL,                 -- expected from each payer
    currency      CHAR(3)      NOT NULL DEFAULT 'NGN',
    due_date      DATE,
    visibility    VARCHAR(10)  NOT NULL DEFAULT 'FAMILY', -- FAMILY: all see who paid; ADMINS: members see only their own
    closed        BOOLEAN      NOT NULL DEFAULT false,
    created_by    UUID         REFERENCES users(id) ON DELETE SET NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version       INT          NOT NULL DEFAULT 0,
    CONSTRAINT ck_dues_amount CHECK (amount_minor > 0 AND amount_minor <= 100000000000),
    CONSTRAINT ck_dues_currency CHECK (currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_dues_visibility CHECK (visibility IN ('FAMILY', 'ADMINS'))
);
CREATE INDEX ix_dues_family ON dues (family_id, created_at DESC);

-- Who is expected to pay: people on the tree (an elder without the app can still owe and pay).
CREATE TABLE dues_payers (
    dues_id    UUID NOT NULL REFERENCES dues(id)    ON DELETE CASCADE,
    person_id  UUID NOT NULL REFERENCES persons(id) ON DELETE CASCADE,
    PRIMARY KEY (dues_id, person_id)
);

-- Payments recorded by the treasurer (an admin). Part payments are fine.
CREATE TABLE dues_payments (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    dues_id       UUID         NOT NULL REFERENCES dues(id)    ON DELETE CASCADE,
    person_id     UUID         NOT NULL REFERENCES persons(id) ON DELETE CASCADE,
    amount_minor  BIGINT       NOT NULL,
    paid_on       DATE         NOT NULL,
    method        VARCHAR(10)  NOT NULL DEFAULT 'TRANSFER',
    note          VARCHAR(200),
    recorded_by   UUID         REFERENCES users(id) ON DELETE SET NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_payment_amount CHECK (amount_minor > 0),
    CONSTRAINT ck_payment_method CHECK (method IN ('CASH', 'TRANSFER', 'POS', 'OTHER')),
    -- A payment must be from someone on that dues' payer list, and that person can't be taken off
    -- the list while they have payments (NO ACTION). Deleting the person or the dues still works:
    -- both cascades run in the same statement and the check happens at its end.
    CONSTRAINT fk_payment_payer FOREIGN KEY (dues_id, person_id) REFERENCES dues_payers (dues_id, person_id)
);
CREATE INDEX ix_dues_payments ON dues_payments (dues_id, person_id);
