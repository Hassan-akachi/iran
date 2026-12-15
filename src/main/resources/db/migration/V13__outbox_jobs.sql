-- V13: background jobs in PostgreSQL (the "transactional outbox").
-- A job row is inserted in the SAME transaction as the change that needs it, so a job exists
-- exactly when its change committed: no lost work if the server dies, no work for a rolled-back change.
CREATE TABLE outbox_jobs (
    id           UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    kind         VARCHAR(40)  NOT NULL,                -- e.g. media.delete, email.send
    payload      JSONB        NOT NULL,
    status       VARCHAR(12)  NOT NULL DEFAULT 'PENDING',
    attempts     INT          NOT NULL DEFAULT 0,
    run_after    TIMESTAMPTZ  NOT NULL DEFAULT now(),  -- not before; also the lease while running
    last_error   TEXT,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    finished_at  TIMESTAMPTZ,
    CONSTRAINT ck_outbox_status CHECK (status IN ('PENDING', 'DONE', 'DEAD'))
);

-- The worker's query only ever looks at due PENDING rows: a small partial index stays small
-- however many finished jobs pile up.
CREATE INDEX ix_outbox_due ON outbox_jobs (run_after) WHERE status = 'PENDING';
CREATE INDEX ix_outbox_dead ON outbox_jobs (created_at) WHERE status = 'DEAD';
