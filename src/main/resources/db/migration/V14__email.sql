-- V14: email reminders and the weekly family digest.
ALTER TABLE users
    ADD COLUMN email_reminders BOOLEAN NOT NULL DEFAULT false,  -- push already does reminders; email is opt-in
    ADD COLUMN weekly_digest   BOOLEAN NOT NULL DEFAULT true;   -- one email a week, one-click unsubscribe

-- One digest per user per week, even if the job runs twice or on two servers
-- (INSERT ... ON CONFLICT DO NOTHING decides who sends).
CREATE TABLE digest_log (
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    week_start  DATE        NOT NULL,
    sent        BOOLEAN     NOT NULL,          -- false: nothing happened that week, no email
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, week_start)
);
