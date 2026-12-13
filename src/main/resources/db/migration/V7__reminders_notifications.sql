-- V7: reminders. Each user chooses when to be reminded; the server finds upcoming calendar
-- items, queues one job per reminder, and delivers it as a push notification + an inbox entry.

ALTER TABLE users
    ADD COLUMN reminders_enabled    BOOLEAN     NOT NULL DEFAULT true,
    -- 0 = only on the day; 1 = also the day before; up to 14 days ahead.
    ADD COLUMN reminder_days_before INT         NOT NULL DEFAULT 1 CHECK (reminder_days_before BETWEEN 0 AND 14),
    -- Local hour (0-23) to receive reminders, in the user's own time zone.
    ADD COLUMN reminder_hour        INT         NOT NULL DEFAULT 8 CHECK (reminder_hour BETWEEN 0 AND 23),
    ADD COLUMN time_zone            VARCHAR(40) NOT NULL DEFAULT 'Africa/Lagos';

-- Phones/browsers that can receive push notifications (Firebase Cloud Messaging tokens).
CREATE TABLE device_tokens (
    id            UUID PRIMARY KEY,
    user_id       UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token         VARCHAR(512) NOT NULL UNIQUE,
    platform      VARCHAR(10)  NOT NULL CHECK (platform IN ('ANDROID', 'IOS', 'WEB')),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_seen_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_device_tokens_user ON device_tokens (user_id);

-- The in-app inbox (also the record of what was sent).
CREATE TABLE notifications (
    id          UUID PRIMARY KEY,
    user_id     UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    family_id   UUID                  REFERENCES families(id) ON DELETE CASCADE,
    kind        VARCHAR(30)  NOT NULL,
    title       VARCHAR(200) NOT NULL,
    body        VARCHAR(500),
    event_id    UUID,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    read_at     TIMESTAMPTZ
);
CREATE INDEX idx_notifications_inbox ON notifications (user_id, created_at DESC);

-- Exactly-once reminders: one row per (user, item, reminder date). The scheduler INSERTs
-- before queueing; if the row already exists (job re-ran, two instances), nothing is sent again.
CREATE TABLE reminder_log (
    user_id     UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    item_key    VARCHAR(200) NOT NULL,
    remind_on   DATE         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, item_key, remind_on)
);

-- Jobs that failed every retry (in-memory queue mode). With RabbitMQ they go to a dead-letter queue instead.
CREATE TABLE dead_letters (
    id          UUID PRIMARY KEY,
    job_type    VARCHAR(40)   NOT NULL,
    payload     VARCHAR(4000) NOT NULL,
    error       VARCHAR(1000),
    attempts    INT           NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);
