-- V4: memories library + idempotency keys.

-- scope:
--   PERSONAL    about specific people (tagged in memory_people)
--   GENERATION  a shared album for one generation (e.g. "Gen 2: the siblings growing up")
--   FAMILY      the whole family (reunions, weddings, burials, naming ceremonies)
CREATE TABLE memories (
    id           UUID PRIMARY KEY,
    family_id    UUID         NOT NULL REFERENCES families(id) ON DELETE CASCADE,
    scope        VARCHAR(12)  NOT NULL CHECK (scope IN ('PERSONAL', 'GENERATION', 'FAMILY')),
    generation   INT          CHECK (generation >= 1),
    title        VARCHAR(160) NOT NULL,
    story        VARCHAR(5000),
    memory_date  DATE,
    place        VARCHAR(160),
    created_by   UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    version      INT          NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK ((scope = 'GENERATION') = (generation IS NOT NULL))
);

-- Keyset pagination reads "newest first" within a family: this index serves exactly that ORDER BY.
CREATE INDEX idx_memories_feed ON memories (family_id, created_at DESC, id DESC);
CREATE INDEX idx_memories_generation ON memories (family_id, generation) WHERE scope = 'GENERATION';

-- Who appears in / is the subject of a memory.
CREATE TABLE memory_people (
    memory_id  UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    person_id  UUID NOT NULL REFERENCES persons(id)  ON DELETE CASCADE,
    PRIMARY KEY (memory_id, person_id)
);
CREATE INDEX idx_memory_people_person ON memory_people (person_id);

-- Files live in Cloudinary; we store only where to find them.
CREATE TABLE memory_media (
    id             UUID PRIMARY KEY,
    memory_id      UUID         NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    kind           VARCHAR(10)  NOT NULL CHECK (kind IN ('PHOTO', 'VIDEO', 'AUDIO')),
    public_id      VARCHAR(255) NOT NULL,
    url            VARCHAR(500) NOT NULL,
    thumbnail_url  VARCHAR(500),
    position       INT          NOT NULL DEFAULT 0
);
CREATE INDEX idx_memory_media_memory ON memory_media (memory_id);

-- "Idempotency-Key" header: the same key from the same user returns the first result instead
-- of creating a duplicate (e.g. the app retried after a network drop).
CREATE TABLE idempotency_keys (
    id           UUID PRIMARY KEY,
    user_id      UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    idem_key     VARCHAR(100) NOT NULL,
    resource_id  UUID         NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (user_id, idem_key)
);

-- Demo memories for the Ogunleye family (text only; add photos from the app).
INSERT INTO memories (id, family_id, scope, generation, title, story, memory_date, place, created_by, created_at) VALUES
('b0000000-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', 'FAMILY', NULL,
 'Christmas reunion in Ogbomoso', 'All four generations under one roof for the first time. Pa Adewale played the talking drum after dinner.',
 '2014-12-25', 'Ogbomoso', '22222222-2222-2222-2222-222222222222', now() - interval '5 days'),
('b0000000-0000-0000-0000-000000000002', '11111111-1111-1111-1111-111111111111', 'GENERATION', 2,
 'Growing up in the family house', 'Olusegun, Olabisi and Babatunde remember the mango tree, the well, and Mama Abike''s indigo dye pots.',
 '1970-06-01', 'Ogbomoso', '22222222-2222-2222-2222-222222222222', now() - interval '4 days'),
('b0000000-0000-0000-0000-000000000003', '11111111-1111-1111-1111-111111111111', 'PERSONAL', NULL,
 'Pa Adewale at the Ogbomoso festival', 'He drummed for the Soun''s procession every year until 1998.',
 '1972-08-15', 'Ogbomoso', '22222222-2222-2222-2222-222222222222', now() - interval '3 days'),
('b0000000-0000-0000-0000-000000000004', '11111111-1111-1111-1111-111111111111', 'GENERATION', 3,
 'Cousins'' trip to Ikogosi springs', 'Tolulope, Damilola, Ayomide and the twins: warm spring meets cold spring.',
 '2001-04-14', 'Ikogosi, Ekiti', '22222222-2222-2222-2222-222222222222', now() - interval '2 days'),
('b0000000-0000-0000-0000-000000000005', '11111111-1111-1111-1111-111111111111', 'PERSONAL', NULL,
 'Ireoluwa''s naming ceremony', 'Eight days old. Grandma Funmilayo chose the name Ireoluwa: the goodness of God.',
 '2015-03-11', 'Lagos', '22222222-2222-2222-2222-222222222222', now() - interval '1 day');

INSERT INTO memory_people (memory_id, person_id) VALUES
('b0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001'),
('b0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000002'),
('b0000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000003'),
('b0000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000005'),
('b0000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000007'),
('b0000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001'),
('b0000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000008'),
('b0000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000010'),
('b0000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000011'),
('b0000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000012'),
('b0000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000013'),
('b0000000-0000-0000-0000-000000000005', 'a0000000-0000-0000-0000-000000000014'),
('b0000000-0000-0000-0000-000000000005', 'a0000000-0000-0000-0000-000000000004');
