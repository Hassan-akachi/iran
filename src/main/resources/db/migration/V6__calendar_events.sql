-- V6: family events with RSVPs.
-- Birthdays, wedding anniversaries and remembrance days are NOT stored: the API computes them
-- from persons.birth_date / death_date and relationships.start_date, so they can never go stale.

CREATE TABLE family_events (
    id           UUID PRIMARY KEY,
    family_id    UUID         NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    title        VARCHAR(160) NOT NULL,
    type         VARCHAR(12)  NOT NULL CHECK (type IN ('REUNION', 'WEDDING', 'NAMING', 'FUNERAL', 'BIRTHDAY', 'MEETING', 'OTHER')),
    description  VARCHAR(4000),
    location     VARCHAR(200),
    -- All-day events are stored at 12:00 UTC on their date, so the date is the same
    -- for relatives anywhere from UTC-11 to UTC+11 (Lagos, London, Houston...).
    all_day      BOOLEAN      NOT NULL DEFAULT false,
    starts_at    TIMESTAMPTZ  NOT NULL,
    ends_at      TIMESTAMPTZ,
    created_by   UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    version      INT          NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (ends_at IS NULL OR ends_at >= starts_at)
);
CREATE INDEX idx_family_events_window ON family_events (family_id, starts_at);

CREATE TABLE event_rsvps (
    id          UUID PRIMARY KEY,
    event_id    UUID        NOT NULL REFERENCES family_events(id) ON DELETE CASCADE,
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status      VARCHAR(10) NOT NULL CHECK (status IN ('GOING', 'MAYBE', 'NOT_GOING')),
    guests      INT         NOT NULL DEFAULT 0 CHECK (guests BETWEEN 0 AND 20),  -- extra people they bring
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (event_id, user_id)                                                    -- one answer per person
);

-- Demo: an end-of-year reunion two weeks from the seed date, and the demo owner's RSVP.
INSERT INTO family_events (id, family_id, title, type, description, location, all_day, starts_at, created_by) VALUES
('c0000000-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111',
 'Ogunleye end-of-year reunion', 'REUNION',
 'Everyone home to the family house. Bring old photos for the memories library!',
 'Family house, Ogbomoso', true, '2026-12-26 12:00:00+00', '22222222-2222-2222-2222-222222222222'),
('c0000000-0000-0000-0000-000000000002', '11111111-1111-1111-1111-111111111111',
 'Family meeting: planning Pa Adewale''s centenary', 'MEETING',
 'Video call to plan the 2028 centenary celebration.',
 'Online (link in the family WhatsApp group)', false, '2027-01-10 17:00:00+00', '22222222-2222-2222-2222-222222222222');

INSERT INTO event_rsvps (id, event_id, user_id, status, guests) VALUES
('d0000000-0000-0000-0000-000000000001', 'c0000000-0000-0000-0000-000000000001',
 '22222222-2222-2222-2222-222222222222', 'GOING', 3);
