-- V5: richer person profiles and family details.
-- A person is NOT an account: profiles exist for anyone (a great-grandfather, a newborn).
-- When that relative signs up later, they claim the profile (family_members.person_id).

ALTER TABLE persons
    ADD COLUMN middle_name              VARCHAR(80),
    ADD COLUMN place_of_birth           VARCHAR(120),
    ADD COLUMN biography                VARCHAR(5000),
    ADD COLUMN education                VARCHAR(200),
    ADD COLUMN current_address          VARCHAR(250),
    ADD COLUMN phone                    VARCHAR(25),
    ADD COLUMN profile_photo_public_id  VARCHAR(255),
    ADD COLUMN profile_photo_url        VARCHAR(500),
    -- Explicit, because someone can be known to have died without a known date of death.
    ADD COLUMN is_living                BOOLEAN NOT NULL DEFAULT true;

UPDATE persons SET is_living = false WHERE death_date IS NOT NULL;
ALTER TABLE persons ADD CONSTRAINT persons_death_means_not_living CHECK (death_date IS NULL OR NOT is_living);

-- Social links, in the order the person added them. Only http(s) URLs are stored (built by the API).
CREATE TABLE person_social_links (
    person_id  UUID         NOT NULL REFERENCES persons(id) ON DELETE CASCADE,
    position   INT          NOT NULL,
    platform   VARCHAR(20)  NOT NULL
               CHECK (platform IN ('FACEBOOK', 'INSTAGRAM', 'X', 'LINKEDIN', 'TIKTOK', 'WHATSAPP', 'YOUTUBE', 'WEBSITE')),
    url        VARCHAR(500) NOT NULL CHECK (url LIKE 'https://%' OR url LIKE 'http://%'),
    PRIMARY KEY (person_id, position)
);

ALTER TABLE families
    ADD COLUMN description      VARCHAR(2000),
    ADD COLUMN origin_location  VARCHAR(160),
    ADD COLUMN motto            VARCHAR(200),
    ADD COLUMN logo_public_id   VARCHAR(255),
    ADD COLUMN logo_url         VARCHAR(500),
    ADD COLUMN created_by       UUID REFERENCES users(id) ON DELETE SET NULL;

-- Demo data
UPDATE families SET
    description     = 'Descendants of Pa Adewale and Mama Abike Ogunleye of Ogbomoso: drummers, dyers, teachers and builders.',
    origin_location = 'Ogbomoso, Oyo State',
    motto           = 'Ilé la ń wò ká tó sọ ọmọ lórúkọ',
    created_by      = '22222222-2222-2222-2222-222222222222'
WHERE id = '11111111-1111-1111-1111-111111111111';

UPDATE persons SET place_of_birth = 'Ogbomoso',
    biography = 'Farmer and talking-drummer. Drummed for the Soun''s procession every year until 1998. Built the family house in 1966.'
WHERE id = 'a0000000-0000-0000-0000-000000000001';

UPDATE persons SET place_of_birth = 'Ogbomoso',
    biography = 'Adire cloth dyer and trader, known across Oyo for her deep indigo.'
WHERE id = 'a0000000-0000-0000-0000-000000000002';

UPDATE persons SET middle_name = 'Adebayo', place_of_birth = 'Ogbomoso',
    education = 'B.Sc. Civil Engineering, University of Ibadan',
    biography = 'Retired civil engineer who worked on roads across the South-West.'
WHERE id = 'a0000000-0000-0000-0000-000000000003';

UPDATE persons SET middle_name = 'Oluwaseun', place_of_birth = 'Ogbomoso',
    education = 'B.Sc. Computer Science, Obafemi Awolowo University',
    current_address = 'Yaba, Lagos',
    phone = '+234 800 000 0008',
    biography = 'Software engineer in Lagos. Started this family tree in 2026.'
WHERE id = 'a0000000-0000-0000-0000-000000000008';

INSERT INTO person_social_links (person_id, position, platform, url) VALUES
('a0000000-0000-0000-0000-000000000008', 0, 'WEBSITE', 'https://example.com');
