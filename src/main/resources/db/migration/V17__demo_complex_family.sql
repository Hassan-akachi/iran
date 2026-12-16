-- V17: grow the Ogunleye demo family into a realistic, complicated one, to test the tree, the
-- kinship words, the health patterns and the map against the structures real families have.
--
-- Pa Adewale (1928–2004) married four times:
--   1. Mama Abike      1952  (already in V2)      widowed when Pa died in 2004
--   2. Morenike        1958  "Mama Bayo"          died 1999: Pa was widowed of her
--   3. Iyabode         1965  "Mama Bukola"        DIVORCED 1973; remarried Ganiyu Oladipo in 1975
--   4. Ajoke           1980  "Mama Deola"         widowed 2004; remarried Kolawole Adigun in 2008
--
-- What this exercises:
--   polygamy ............ four wives, children of each, co-wives (orogún / kishiya / ضرّة)
--   half-siblings ....... through the father (Pa's children) and through the mother (Bukola and Wasiu)
--   child died first .... Adebayo (died aged 12, 1972) and baby Adunni (1997) died before their parents
--   posthumous birth .... Babarinsa ("father ran away") born four months after Pa died
--   age vs generation ... Ayodeji (b. 1985) is Tolulope's (b. 1984) uncle, yet younger than him
--   divorce ............. Pa & Iyabode; Damilola & Obinna Eze (2019): former wife, former stepmother
--   remarriage .......... after divorce (Iyabode, Damilola, Obinna) and after widowhood (Ajoke, Rasheed)
--   step-family ......... stepmother, stepfather, stepchildren, stepsiblings across blended families
--   adoption, 4 parents . Toyin: birth parents Kemi (died days after her birth) & Rasheed, adopted
--                         by her uncle Femi and his wife Ngozi; kinship words say "adoptive father"
--   adoption, closed .... Chiamaka: adopted by Bukola & Chinedu, no birth parents recorded
--   fostering ........... Kayode, apprenticed to and raised by Babatunde the drummer
--   unknown dates ....... Ganiyu Oladipo: birth date unknown, known to have died, date unknown
--   inter-ethnic ........ Yorùbá–Igbo marriages (Femi & Ngozi, Bukola & Chinedu, Damilola & Obinna)
--   health .............. hereditary risks follow BIRTH links only: Chiamaka (adopted) doesn't
--                         inherit Pa's hypertension pattern; Toyin does inherit her birth line's
--
-- Fixed ids continue the V2 pattern (a0000000-...-0000000000NN), from 16.

-- ---------------------------------------------------------------- people
INSERT INTO persons (id, family_id, first_name, middle_name, last_name, maiden_name, preferred_name, gender,
                     birth_date, death_date, is_living, hometown, place_of_birth, residence, occupation, name_meaning, biography)
SELECT v.id::uuid, '11111111-1111-1111-1111-111111111111', v.first_name, v.middle_name, v.last_name, v.maiden_name,
       v.preferred_name, v.gender, v.birth_date::date, v.death_date::date, v.is_living, v.hometown, v.born, v.lives,
       v.occupation, v.meaning, v.bio
FROM (VALUES
 -- Pa's second wife and her children
 ('a0000000-0000-0000-0000-000000000016', 'Morenike', NULL, 'Ogunleye', 'Oyelaran', 'Mama Bayo', 'FEMALE', '1940-07-12', '1999-03-04', false,
  'Iseyin', 'Iseyin', 'Ogbomoso', 'Kola-nut trader', 'I have found one to cherish',
  'Pa Adewale''s second wife. Known in the compound as Mama Bayo, after her first son.'),
 ('a0000000-0000-0000-0000-000000000017', 'Adebayo', NULL, 'Ogunleye', NULL, 'Bayo', 'MALE', '1960-01-09', '1972-05-30', false,
  'Ogbomoso', 'Ogbomoso', 'Ogbomoso', NULL, 'The crown meets joy',
  'Died of measles at twelve. His mother kept his school slate for the rest of her life.'),
 ('a0000000-0000-0000-0000-000000000018', 'Oluwakemi', NULL, 'Balogun', 'Ogunleye', 'Kemi', 'FEMALE', '1962-10-03', '2005-06-18', false,
  'Ogbomoso', 'Ogbomoso', 'Ibadan', 'Seamstress', 'God pampers me',
  'Died three days after her daughter Toyin was born.'),
 ('a0000000-0000-0000-0000-000000000019', 'Oluwafemi', NULL, 'Ogunleye', NULL, 'Femi', 'MALE', '1966-02-14', NULL, true,
  'Ogbomoso', 'Ogbomoso', 'Lagos', 'Transport business owner', 'God loves me', NULL),

 -- Pa's third wife (divorced 1973), her second husband and their son
 ('a0000000-0000-0000-0000-000000000020', 'Iyabode', NULL, 'Oladipo', 'Lawal', 'Mama Bukola', 'FEMALE', '1945-04-22', NULL, true,
  'Oyo', 'Oyo', 'Oyo', 'Food seller', 'Mother has come back',
  'Married Pa Adewale in 1965; they divorced in 1973. She married Ganiyu Oladipo in 1975.'),
 ('a0000000-0000-0000-0000-000000000021', 'Bukola', NULL, 'Okafor', 'Ogunleye', NULL, 'FEMALE', '1967-09-09', NULL, true,
  'Ogbomoso', 'Ogbomoso', 'Lagos', 'Accountant', 'Added to wealth', NULL),
 ('a0000000-0000-0000-0000-000000000022', 'Ganiyu', NULL, 'Oladipo', NULL, NULL, 'MALE', NULL, NULL, false,
  'Oyo', NULL, 'Oyo', 'Tailor', NULL,
  'Iyabode''s second husband. The family knows he has passed on but not his dates.'),
 ('a0000000-0000-0000-0000-000000000023', 'Wasiu', NULL, 'Oladipo', NULL, NULL, 'MALE', '1977-11-30', NULL, true,
  'Oyo', 'Oyo', 'Ibadan', 'Mechanic', NULL, NULL),

 -- Pa's fourth wife, her children (one born after Pa died) and her second husband
 ('a0000000-0000-0000-0000-000000000024', 'Ajoke', NULL, 'Adigun', 'Salami', 'Mama Deola', 'FEMALE', '1958-02-02', NULL, true,
  'Ilorin', 'Ilorin', 'Ilorin', 'Hairdresser', 'One whom all gather to pamper',
  'Pa Adewale''s fourth wife. Widowed in 2004; married Kolawole Adigun in 2008.'),
 ('a0000000-0000-0000-0000-000000000025', 'Adeola', NULL, 'Ogunleye', NULL, 'Deola', 'FEMALE', '1982-05-05', NULL, true,
  'Ogbomoso', 'Ogbomoso', 'Johannesburg', 'Fashion designer', 'Crown of wealth', NULL),
 ('a0000000-0000-0000-0000-000000000026', 'Ayodeji', NULL, 'Ogunleye', NULL, 'Deji', 'MALE', '1985-08-19', NULL, true,
  'Ogbomoso', 'Ogbomoso', 'Lagos', 'Data analyst', 'Joy has doubled',
  'Tolulope''s uncle, though a year younger than him.'),
 ('a0000000-0000-0000-0000-000000000027', 'Babarinsa', NULL, 'Ogunleye', NULL, 'Rinsa', 'MALE', '2004-12-20', NULL, true,
  'Ogbomoso', 'Lagos', 'Ilorin', 'University student', 'Father ran away: a name for a child born after his father''s death',
  'Born four months after Pa Adewale died.'),
 ('a0000000-0000-0000-0000-000000000028', 'Kolawole', NULL, 'Adigun', NULL, NULL, 'MALE', '1955-03-03', NULL, true,
  'Ilorin', 'Ilorin', 'Ilorin', 'Retired soldier', 'Brings wealth home', NULL),

 -- Kemi's family: widower Rasheed, their children, his second wife and son
 ('a0000000-0000-0000-0000-000000000029', 'Rasheed', NULL, 'Balogun', NULL, NULL, 'MALE', '1959-12-12', NULL, true,
  'Iseyin', 'Iseyin', 'Ibadan', 'Civil servant', NULL, NULL),
 ('a0000000-0000-0000-0000-000000000030', 'Olanrewaju', NULL, 'Balogun', NULL, 'Lanre', 'MALE', '1987-04-04', NULL, true,
  'Iseyin', 'Ibadan', 'Dubai', 'Pilot', 'Wealth keeps growing', NULL),
 ('a0000000-0000-0000-0000-000000000031', 'Oluwatoyin', NULL, 'Ogunleye', NULL, 'Toyin', 'FEMALE', '2005-06-15', NULL, true,
  'Ogbomoso', 'Ibadan', 'Lagos', 'Nursing student', 'God is worthy of praise',
  'Born to Kemi and Rasheed Balogun. After her mother died, her uncle Femi and his wife Ngozi adopted her in 2007.'),
 ('a0000000-0000-0000-0000-000000000032', 'Funke', NULL, 'Balogun', 'Adebisi', NULL, 'FEMALE', '1972-08-08', NULL, true,
  'Ibadan', 'Ibadan', 'Ibadan', 'Caterer', 'Someone to cherish', NULL),
 ('a0000000-0000-0000-0000-000000000033', 'Oluwaseyi', NULL, 'Balogun', NULL, 'Seyi', 'MALE', '2010-01-25', NULL, true,
  'Iseyin', 'Ibadan', 'Ibadan', 'Pupil', 'God has done this', NULL),

 -- Femi's family (Yorùbá–Igbo marriage), including a baby who died
 ('a0000000-0000-0000-0000-000000000034', 'Ngozi', NULL, 'Ogunleye', 'Nwosu', NULL, 'FEMALE', '1970-11-11', NULL, true,
  'Enugu', 'Enugu', 'Lagos', 'Nurse', 'Blessing', NULL),
 ('a0000000-0000-0000-0000-000000000035', 'Adedayo', NULL, 'Ogunleye', NULL, 'Dayo', 'MALE', '1998-03-17', NULL, true,
  'Ogbomoso', 'Lagos', 'Lagos', 'Software developer', 'The crown became joy', NULL),
 ('a0000000-0000-0000-0000-000000000044', 'Adunni', NULL, 'Ogunleye', NULL, NULL, 'FEMALE', '1997-02-01', '1997-05-10', false,
  'Ogbomoso', 'Lagos', 'Lagos', NULL, 'Sweet to have', 'Femi and Ngozi''s first child. She lived for three months.'),

 -- Bukola's family: husband Chinedu and their adopted daughter
 ('a0000000-0000-0000-0000-000000000036', 'Chinedu', NULL, 'Okafor', NULL, NULL, 'MALE', '1964-06-06', NULL, true,
  'Onitsha', 'Onitsha', 'Lagos', 'Engineer', 'God leads', NULL),
 ('a0000000-0000-0000-0000-000000000037', 'Chiamaka', NULL, 'Okafor', NULL, NULL, 'FEMALE', '2001-02-28', NULL, true,
  'Onitsha', 'Lagos', 'Manchester', 'Medical student', 'God is beautiful',
  'Adopted as a baby by Bukola and Chinedu in 2001.'),

 -- Damilola's two marriages
 ('a0000000-0000-0000-0000-000000000038', 'Obinna', NULL, 'Eze', NULL, NULL, 'MALE', '1985-01-20', NULL, true,
  'Enugu', 'Enugu', 'Lagos', 'Lawyer', 'Father''s heart', NULL),
 ('a0000000-0000-0000-0000-000000000039', 'Chidera', NULL, 'Eze', NULL, NULL, 'MALE', '2014-09-02', NULL, true,
  'Enugu', 'Lagos', 'Lagos', 'Pupil', 'What God has written', 'Lives with his mother; spends holidays with his father.'),
 ('a0000000-0000-0000-0000-000000000040', 'Amaka', NULL, 'Eze', 'Obi', NULL, 'FEMALE', '1990-03-21', NULL, true,
  'Onitsha', 'Onitsha', 'Lagos', 'Pharmacist', 'Beautiful', NULL),
 ('a0000000-0000-0000-0000-000000000041', 'Nkechi', NULL, 'Eze', NULL, NULL, 'FEMALE', '2022-04-10', NULL, true,
  'Enugu', 'Lagos', 'Lagos', NULL, 'God''s gift', NULL),
 ('a0000000-0000-0000-0000-000000000042', 'Oluwaseun', NULL, 'Adebayo', NULL, 'Seun', 'MALE', '1986-10-10', NULL, true,
  'Ogbomoso', 'Lagos', 'Lagos', 'Photographer', 'We thank God', NULL),
 ('a0000000-0000-0000-0000-000000000043', 'Ifeoluwa', NULL, 'Adebayo', NULL, 'Ife', 'FEMALE', '2025-01-14', NULL, true,
  'Ogbomoso', 'Lagos', 'Lagos', NULL, 'The love of God', NULL),

 -- Babatunde's foster son, who carried on Pa's talking drum
 ('a0000000-0000-0000-0000-000000000045', 'Kayode', NULL, 'Ajala', NULL, NULL, 'MALE', '1999-07-07', NULL, true,
  'Ogbomoso', 'Ogbomoso', 'Lagos', 'Talking drummer', 'Brought joy home',
  'Babatunde''s apprentice from 2008, and the son he raised. Plays Pa Adewale''s old drum.')
) AS v(id, first_name, middle_name, last_name, maiden_name, preferred_name, gender, birth_date, death_date, is_living,
       hometown, born, lives, occupation, meaning, bio)
ON CONFLICT (id) DO NOTHING;

-- ---------------------------------------------------------------- marriages
-- Mama Abike's marriage ended when Pa died.
UPDATE relationships SET end_date = '2004-08-02', end_reason = 'WIDOWED'
WHERE type = 'SPOUSE_OF' AND end_reason IS NULL
  AND ((from_person_id = 'a0000000-0000-0000-0000-000000000001' AND to_person_id = 'a0000000-0000-0000-0000-000000000002')
    OR (from_person_id = 'a0000000-0000-0000-0000-000000000002' AND to_person_id = 'a0000000-0000-0000-0000-000000000001'));

INSERT INTO relationships (id, family_id, from_person_id, to_person_id, type, start_date, end_date, end_reason)
SELECT gen_random_uuid(), '11111111-1111-1111-1111-111111111111',
       ('a0000000-0000-0000-0000-0000000000' || f)::uuid, ('a0000000-0000-0000-0000-0000000000' || t)::uuid,
       'SPOUSE_OF', s::date, e::date, r
FROM (VALUES
    ('01', '16', '1958-03-15', '1999-03-04', 'WIDOWED'),   -- Pa & Morenike: she died
    ('01', '20', '1965-01-10', '1973-06-01', 'DIVORCED'),  -- Pa & Iyabode
    ('01', '24', '1980-12-27', '2004-08-02', 'WIDOWED'),   -- Pa & Ajoke: he died
    ('22', '20', '1975-02-14', NULL,         'WIDOWED'),   -- Ganiyu & Iyabode: he died, date unknown
    ('28', '24', '2008-05-17', NULL,         NULL),        -- Kolawole & Ajoke
    ('29', '18', '1985-11-30', '2005-06-18', 'WIDOWED'),   -- Rasheed & Kemi: she died
    ('29', '32', '2008-09-20', NULL,         NULL),        -- Rasheed & Funke
    ('19', '34', '1996-04-13', NULL,         NULL),        -- Femi & Ngozi
    ('36', '21', '1995-12-02', NULL,         NULL),        -- Chinedu & Bukola
    ('38', '10', '2012-12-15', '2019-03-01', 'DIVORCED'),  -- Obinna & Damilola
    ('38', '40', '2021-06-05', NULL,         NULL),        -- Obinna & Amaka
    ('42', '10', '2023-02-18', NULL,         NULL)         -- Seun & Damilola
) AS m(f, t, s, e, r)
WHERE NOT EXISTS (SELECT 1 FROM relationships x
                  WHERE x.type = 'SPOUSE_OF'
                    AND ((x.from_person_id, x.to_person_id) = (('a0000000-0000-0000-0000-0000000000' || m.f)::uuid, ('a0000000-0000-0000-0000-0000000000' || m.t)::uuid)
                      OR (x.from_person_id, x.to_person_id) = (('a0000000-0000-0000-0000-0000000000' || m.t)::uuid, ('a0000000-0000-0000-0000-0000000000' || m.f)::uuid)));

-- ---------------------------------------------------------------- parents
INSERT INTO relationships (id, family_id, from_person_id, to_person_id, type, parent_kind, start_date)
SELECT gen_random_uuid(), '11111111-1111-1111-1111-111111111111',
       ('a0000000-0000-0000-0000-0000000000' || f)::uuid, ('a0000000-0000-0000-0000-0000000000' || t)::uuid,
       'PARENT_OF', k, s::date
FROM (VALUES
    -- Pa & Morenike → Adebayo, Kemi, Femi
    ('01', '17', 'BIRTH', NULL), ('16', '17', 'BIRTH', NULL),
    ('01', '18', 'BIRTH', NULL), ('16', '18', 'BIRTH', NULL),
    ('01', '19', 'BIRTH', NULL), ('16', '19', 'BIRTH', NULL),
    -- Pa & Iyabode → Bukola;  Iyabode & Ganiyu → Wasiu
    ('01', '21', 'BIRTH', NULL), ('20', '21', 'BIRTH', NULL),
    ('20', '23', 'BIRTH', NULL), ('22', '23', 'BIRTH', NULL),
    -- Pa & Ajoke → Adeola, Ayodeji, Babarinsa
    ('01', '25', 'BIRTH', NULL), ('24', '25', 'BIRTH', NULL),
    ('01', '26', 'BIRTH', NULL), ('24', '26', 'BIRTH', NULL),
    ('01', '27', 'BIRTH', NULL), ('24', '27', 'BIRTH', NULL),
    -- Kemi & Rasheed → Lanre, Toyin;  Rasheed & Funke → Seyi
    ('18', '30', 'BIRTH', NULL), ('29', '30', 'BIRTH', NULL),
    ('18', '31', 'BIRTH', NULL), ('29', '31', 'BIRTH', NULL),
    ('29', '33', 'BIRTH', NULL), ('32', '33', 'BIRTH', NULL),
    -- Femi & Ngozi → Adunni, Dayo; and adopted Toyin (her 3rd and 4th parents)
    ('19', '44', 'BIRTH', NULL), ('34', '44', 'BIRTH', NULL),
    ('19', '35', 'BIRTH', NULL), ('34', '35', 'BIRTH', NULL),
    ('19', '31', 'ADOPTIVE', '2007-03-01'), ('34', '31', 'ADOPTIVE', '2007-03-01'),
    -- Bukola & Chinedu → Chiamaka (adopted)
    ('21', '37', 'ADOPTIVE', '2001-06-01'), ('36', '37', 'ADOPTIVE', '2001-06-01'),
    -- Damilola & Obinna → Chidera;  Obinna & Amaka → Nkechi;  Damilola & Seun → Ife
    ('10', '39', 'BIRTH', NULL), ('38', '39', 'BIRTH', NULL),
    ('38', '41', 'BIRTH', NULL), ('40', '41', 'BIRTH', NULL),
    ('10', '43', 'BIRTH', NULL), ('42', '43', 'BIRTH', NULL),
    -- Babatunde → Kayode (fostered)
    ('07', '45', 'FOSTER', '2008-01-01')
) AS p(f, t, k, s)
WHERE NOT EXISTS (SELECT 1 FROM relationships x
                  WHERE x.type = 'PARENT_OF'
                    AND x.from_person_id = ('a0000000-0000-0000-0000-0000000000' || p.f)::uuid
                    AND x.to_person_id = ('a0000000-0000-0000-0000-0000000000' || p.t)::uuid);

-- ---------------------------------------------------------------- the story, the map, health
UPDATE families SET description =
    'Descendants of Pa Adewale Ogunleye of Ogbomoso, talking-drummer, and his four wives: Mama Abike, '
    || 'Mama Bayo, Mama Bukola and Mama Deola. Drummers, dyers, traders, teachers and builders, now from '
    || 'Ogbomoso to Toronto.'
WHERE id = '11111111-1111-1111-1111-111111111111'
  AND description = 'Descendants of Pa Adewale and Mama Abike Ogunleye of Ogbomoso: drummers, dyers, teachers and builders.';

INSERT INTO places (place_key, query, status, lat, lng, label, country_code) VALUES
('iseyin',       'Iseyin',       'FOUND',   7.9667,   3.6000, 'Iseyin, Oyo State, Nigeria', 'ng'),
('oyo',          'Oyo',          'FOUND',   7.8526,   3.9310, 'Oyo, Oyo State, Nigeria', 'ng'),
('ilorin',       'Ilorin',       'FOUND',   8.4966,   4.5421, 'Ilorin, Kwara State, Nigeria', 'ng'),
('enugu',        'Enugu',        'FOUND',   6.4584,   7.5464, 'Enugu, Enugu State, Nigeria', 'ng'),
('onitsha',      'Onitsha',      'FOUND',   6.1413,   6.8029, 'Onitsha, Anambra State, Nigeria', 'ng'),
('dubai',        'Dubai',        'FOUND',  25.2048,  55.2708, 'Dubai, United Arab Emirates', 'ae'),
('manchester',   'Manchester',   'FOUND',  53.4808,  -2.2426, 'Manchester, United Kingdom', 'gb'),
('johannesburg', 'Johannesburg', 'FOUND', -26.2041,  28.0473, 'Johannesburg, Gauteng, South Africa', 'za')
ON CONFLICT (place_key) DO NOTHING;

INSERT INTO memories (id, family_id, scope, generation, title, story, memory_date, place, created_by, created_at) VALUES
('b0000000-0000-0000-0000-000000000006', '11111111-1111-1111-1111-111111111111', 'FAMILY', NULL,
 'Pa Adewale''s 70th birthday', 'All four houses of the compound came home: Mama Abike''s, Mama Bayo''s and Mama Deola''s children, and Bukola from Lagos. Pa drummed his own oríkì.',
 '1998-03-14', 'Ogbomoso', '22222222-2222-2222-2222-222222222222', now() - interval '12 hours'),
('b0000000-0000-0000-0000-000000000007', '11111111-1111-1111-1111-111111111111', 'PERSONAL', NULL,
 'Remembering Bayo', 'Mama Bayo''s first son. He wanted to be a drummer like his father.',
 '1971-12-25', 'Ogbomoso', '22222222-2222-2222-2222-222222222222', now() - interval '10 hours'),
('b0000000-0000-0000-0000-000000000008', '11111111-1111-1111-1111-111111111111', 'PERSONAL', NULL,
 'Toyin comes home', 'Two years after Aunty Kemi passed, Uncle Femi and Aunty Ngozi adopted Toyin. Her father Rasheed and brother Lanre came to the ceremony.',
 '2007-03-01', 'Lagos', '22222222-2222-2222-2222-222222222222', now() - interval '8 hours'),
('b0000000-0000-0000-0000-000000000009', '11111111-1111-1111-1111-111111111111', 'PERSONAL', NULL,
 'Kayode plays Pa''s drum', 'At Uncle Babatunde''s funeral, Kayode played the talking drum Pa Adewale had given him.',
 '2019-10-19', 'Ogbomoso', '22222222-2222-2222-2222-222222222222', now() - interval '6 hours')
ON CONFLICT (id) DO NOTHING;

INSERT INTO memory_people (memory_id, person_id) VALUES
('b0000000-0000-0000-0000-000000000006', 'a0000000-0000-0000-0000-000000000001'),
('b0000000-0000-0000-0000-000000000006', 'a0000000-0000-0000-0000-000000000002'),
('b0000000-0000-0000-0000-000000000006', 'a0000000-0000-0000-0000-000000000024'),
('b0000000-0000-0000-0000-000000000006', 'a0000000-0000-0000-0000-000000000019'),
('b0000000-0000-0000-0000-000000000006', 'a0000000-0000-0000-0000-000000000021'),
('b0000000-0000-0000-0000-000000000007', 'a0000000-0000-0000-0000-000000000017'),
('b0000000-0000-0000-0000-000000000007', 'a0000000-0000-0000-0000-000000000016'),
('b0000000-0000-0000-0000-000000000008', 'a0000000-0000-0000-0000-000000000031'),
('b0000000-0000-0000-0000-000000000008', 'a0000000-0000-0000-0000-000000000019'),
('b0000000-0000-0000-0000-000000000008', 'a0000000-0000-0000-0000-000000000034'),
('b0000000-0000-0000-0000-000000000008', 'a0000000-0000-0000-0000-000000000029'),
('b0000000-0000-0000-0000-000000000008', 'a0000000-0000-0000-0000-000000000030'),
('b0000000-0000-0000-0000-000000000009', 'a0000000-0000-0000-0000-000000000045'),
('b0000000-0000-0000-0000-000000000009', 'a0000000-0000-0000-0000-000000000007')
ON CONFLICT DO NOTHING;

INSERT INTO health_records (family_id, person_id, category, name, details, since_year, hereditary, visibility, created_by)
SELECT '11111111-1111-1111-1111-111111111111', v.person::uuid, v.category, v.name, v.details, v.since, v.hereditary, v.visibility,
       '22222222-2222-2222-2222-222222222222'
FROM (VALUES
    ('a0000000-0000-0000-0000-000000000016', 'CONDITION',      'Glaucoma',               'Lost most of the sight in one eye.', 1985, true,  'FAMILY'),
    ('a0000000-0000-0000-0000-000000000017', 'CAUSE_OF_DEATH', 'Measles',                NULL,                                   NULL, false, 'FAMILY'),
    ('a0000000-0000-0000-0000-000000000018', 'CAUSE_OF_DEATH', 'Postpartum haemorrhage', NULL,                                   NULL, false, 'FAMILY'),
    ('a0000000-0000-0000-0000-000000000019', 'GENOTYPE',       'AS',                     NULL,                                   NULL, false, 'FAMILY'),
    ('a0000000-0000-0000-0000-000000000034', 'GENOTYPE',       'AS',                     NULL,                                   NULL, false, 'FAMILY')
) AS v(person, category, name, details, since, hereditary, visibility)
WHERE NOT EXISTS (SELECT 1 FROM health_records h WHERE h.person_id = v.person::uuid AND h.name = v.name);
