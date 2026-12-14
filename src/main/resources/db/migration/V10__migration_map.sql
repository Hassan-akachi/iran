-- V10: the family migration map.
--   persons.residence  the town or city someone lives in now (or last lived in). City-level on
--                      purpose: the full current_address stays private to the profile page.
--   places             a cache of place name → coordinates. A background job fills it from
--                      OpenStreetMap's Nominatim at 1 request per second (their usage policy),
--                      so each place name is looked up once, ever, for every family.

ALTER TABLE persons ADD COLUMN residence VARCHAR(120);

CREATE TABLE places (
    place_key    VARCHAR(160)  PRIMARY KEY,           -- normalised name: lower case, no accents
    query        VARCHAR(160)  NOT NULL,              -- the name as people typed it (first seen)
    status       VARCHAR(10)   NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','FOUND','NOT_FOUND')),
    lat          DOUBLE PRECISION CHECK (lat BETWEEN -90 AND 90),
    lng          DOUBLE PRECISION CHECK (lng BETWEEN -180 AND 180),
    label        VARCHAR(200),                        -- e.g. "Ogbomoso, Oyo State, Nigeria"
    country_code VARCHAR(2),
    attempts     INT           NOT NULL DEFAULT 0,
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_found_has_coords CHECK (status <> 'FOUND' OR (lat IS NOT NULL AND lng IS NOT NULL))
);

-- The job picks the oldest pending places first.
CREATE INDEX ix_places_pending ON places (updated_at) WHERE status = 'PENDING';

-- Coordinates for the demo family's places, so the demo map works without any lookups.
INSERT INTO places (place_key, query, status, lat, lng, label, country_code) VALUES
('ogbomoso',            'Ogbomoso',            'FOUND',  8.1337,   4.2401, 'Ogbomoso, Oyo State, Nigeria', 'ng'),
('ogbomoso, oyo state', 'Ogbomoso, Oyo State', 'FOUND',  8.1337,   4.2401, 'Ogbomoso, Oyo State, Nigeria', 'ng'),
('abeokuta',            'Abeokuta',            'FOUND',  7.1475,   3.3619, 'Abeokuta, Ogun State, Nigeria', 'ng'),
('ilesa',               'Ilesa',               'FOUND',  7.6290,   4.7416, 'Ilesa, Osun State, Nigeria', 'ng'),
('ibadan',              'Ibadan',              'FOUND',  7.3775,   3.9470, 'Ibadan, Oyo State, Nigeria', 'ng'),
('lagos',               'Lagos',               'FOUND',  6.5244,   3.3792, 'Lagos, Nigeria', 'ng'),
('abuja',               'Abuja',               'FOUND',  9.0765,   7.3986, 'Abuja, Federal Capital Territory, Nigeria', 'ng'),
('london',              'London',              'FOUND', 51.5074,  -0.1278, 'London, United Kingdom', 'gb'),
('london, uk',          'London, UK',          'FOUND', 51.5074,  -0.1278, 'London, United Kingdom', 'gb'),
('toronto',             'Toronto',             'FOUND', 43.6532, -79.3832, 'Toronto, Ontario, Canada', 'ca'),
('houston',             'Houston',             'FOUND', 29.7604, -95.3698, 'Houston, Texas, United States', 'us')
ON CONFLICT (place_key) DO NOTHING;

-- Demo journeys: roots in Ogbomoso / Ilesa / Abeokuta / Ibadan, born across the south-west,
-- now spread over Lagos, Abuja, London, Toronto and Houston. Only fills empty fields.
UPDATE persons p SET
    place_of_birth = COALESCE(p.place_of_birth, v.born),
    residence      = COALESCE(p.residence, v.lives),
    hometown       = v.roots
FROM (VALUES
    ('a0000000-0000-0000-0000-000000000001'::uuid, 'Ogbomoso', 'Ogbomoso', 'Ogbomoso'),
    ('a0000000-0000-0000-0000-000000000002'::uuid, 'Ogbomoso', 'Ogbomoso', 'Ogbomoso'),
    ('a0000000-0000-0000-0000-000000000003'::uuid, 'Ogbomoso', 'Ogbomoso', 'Abeokuta'),
    ('a0000000-0000-0000-0000-000000000004'::uuid, 'Abeokuta', 'Abeokuta', 'Abeokuta'),
    ('a0000000-0000-0000-0000-000000000005'::uuid, 'Ogbomoso', 'Ogbomoso', 'Abuja'),
    ('a0000000-0000-0000-0000-000000000006'::uuid, 'Ilesa',    'Ilesa',    'Abuja'),
    ('a0000000-0000-0000-0000-000000000007'::uuid, 'Ogbomoso', 'Ibadan',   'Lagos'),
    ('a0000000-0000-0000-0000-000000000008'::uuid, 'Ogbomoso', 'Ibadan',   'Toronto'),
    ('a0000000-0000-0000-0000-000000000009'::uuid, 'Ibadan',   'Ibadan',   'Toronto'),
    ('a0000000-0000-0000-0000-000000000010'::uuid, 'Ogbomoso', 'Abeokuta', 'Lagos'),
    ('a0000000-0000-0000-0000-000000000011'::uuid, 'Ilesa',    'Abuja',    'London'),
    ('a0000000-0000-0000-0000-000000000012'::uuid, 'Ilesa',    'Lagos',    'Houston'),
    ('a0000000-0000-0000-0000-000000000013'::uuid, 'Ilesa',    'Lagos',    'London, UK'),
    ('a0000000-0000-0000-0000-000000000014'::uuid, 'Ogbomoso', 'Lagos',    'Toronto'),
    ('a0000000-0000-0000-0000-000000000015'::uuid, 'Ogbomoso', 'Toronto',  'Toronto')
) AS v(id, roots, born, lives)
WHERE p.id = v.id;
