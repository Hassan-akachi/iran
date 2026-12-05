-- V2: the made-up Ogunleye demo family (same people as the design prototype).
-- Fixed ids so you can paste them into requests.http and the Flutter app.
-- Family id: 11111111-1111-1111-1111-111111111111

INSERT INTO families (id, name) VALUES
('11111111-1111-1111-1111-111111111111', 'Ogunleye family');

INSERT INTO persons (id, family_id, first_name, last_name, maiden_name, preferred_name, gender,
                     birth_date, death_date, hometown, occupation, name_meaning) VALUES
('a0000000-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', 'Adewale',  'Ogunleye', NULL,       'Pa Adewale', 'MALE',   '1928-03-14', '2004-08-02', 'Ogbomoso',   'Farmer & talking-drummer',  'The crown has come home'),
('a0000000-0000-0000-0000-000000000002', '11111111-1111-1111-1111-111111111111', 'Abike',    'Ogunleye', 'Akande',   'Mama Abike', 'FEMALE', '1933-11-05', '2015-01-19', 'Ogbomoso',   'Adire cloth dyer & trader', 'Born to be cherished'),
('a0000000-0000-0000-0000-000000000003', '11111111-1111-1111-1111-111111111111', 'Olusegun', 'Ogunleye', NULL,       NULL,         'MALE',   '1955-06-21', NULL,         'Ogbomoso',   'Retired civil engineer',    'God has won the victory'),
('a0000000-0000-0000-0000-000000000004', '11111111-1111-1111-1111-111111111111', 'Funmilayo','Ogunleye', 'Adeyemi',  NULL,         'FEMALE', '1958-09-30', NULL,         'Abeokuta',   'Secondary school principal','Give me joy'),
('a0000000-0000-0000-0000-000000000005', '11111111-1111-1111-1111-111111111111', 'Olabisi',  'Bello',    'Ogunleye', 'Dr. Olabisi','FEMALE', '1960-02-11', NULL,         'Ogbomoso',   'Paediatrician',             'Wealth has multiplied'),
('a0000000-0000-0000-0000-000000000006', '11111111-1111-1111-1111-111111111111', 'Akinkunle','Bello',    NULL,       NULL,         'MALE',   '1957-12-03', NULL,         'Ilesa',      'Banker',                    'Valour fills the house'),
('a0000000-0000-0000-0000-000000000007', '11111111-1111-1111-1111-111111111111', 'Babatunde','Ogunleye', NULL,       NULL,         'MALE',   '1963-04-27', '2019-10-09', 'Ogbomoso',   'Musician',                  'Father has returned'),
('a0000000-0000-0000-0000-000000000008', '11111111-1111-1111-1111-111111111111', 'Tolulope', 'Ogunleye', NULL,       NULL,         'MALE',   '1984-01-15', NULL,         'Lagos',      'Software engineer',         'God deserves praise'),
('a0000000-0000-0000-0000-000000000009', '11111111-1111-1111-1111-111111111111', 'Yetunde',  'Ogunleye', 'Ajayi',    NULL,         'FEMALE', '1986-07-08', NULL,         'Ibadan',     'Pharmacist',                'Mother has returned'),
('a0000000-0000-0000-0000-000000000010', '11111111-1111-1111-1111-111111111111', 'Damilola', 'Ogunleye', NULL,       NULL,         'FEMALE', '1988-05-22', NULL,         'Lagos',      'Architect',                 'Bless me with wealth'),
('a0000000-0000-0000-0000-000000000011', '11111111-1111-1111-1111-111111111111', 'Ayomide',  'Bello',    NULL,       NULL,         'FEMALE', '1990-08-17', NULL,         'Abuja',      'Lawyer',                    'My joy has arrived'),
('a0000000-0000-0000-0000-000000000012', '11111111-1111-1111-1111-111111111111', 'Taiwo',    'Bello',    NULL,       NULL,         'MALE',   '1993-12-01', NULL,         'Lagos',      'Doctor',                    'First to taste the world'),
('a0000000-0000-0000-0000-000000000013', '11111111-1111-1111-1111-111111111111', 'Kehinde',  'Bello',    NULL,       NULL,         'FEMALE', '1993-12-01', NULL,         'London, UK', 'Nurse',                     'The one who came after'),
('a0000000-0000-0000-0000-000000000014', '11111111-1111-1111-1111-111111111111', 'Ireoluwa', 'Ogunleye', NULL,       NULL,         'FEMALE', '2015-03-03', NULL,         'Lagos',      'Pupil',                     'The goodness of God'),
('a0000000-0000-0000-0000-000000000015', '11111111-1111-1111-1111-111111111111', 'Oluwadarasimi','Ogunleye', NULL,   'Darasimi',   'FEMALE', '2019-11-12', NULL,         'Lagos',      'Pupil',                     'God has been good to me');

-- gen_random_uuid() is built into PostgreSQL 13+.
INSERT INTO relationships (id, family_id, from_person_id, to_person_id, type, start_date)
SELECT gen_random_uuid(), '11111111-1111-1111-1111-111111111111',
       ('a0000000-0000-0000-0000-0000000000' || f)::uuid,
       ('a0000000-0000-0000-0000-0000000000' || t)::uuid,
       type, start_date::date
FROM (VALUES
    -- marriages
    ('01', '02', 'SPOUSE_OF', '1952-12-20'),
    ('03', '04', 'SPOUSE_OF', '1982-04-17'),
    ('06', '05', 'SPOUSE_OF', '1989-06-10'),
    ('08', '09', 'SPOUSE_OF', '2013-11-23'),
    -- Pa Adewale & Mama Abike → Olusegun, Olabisi, Babatunde
    ('01', '03', 'PARENT_OF', NULL), ('02', '03', 'PARENT_OF', NULL),
    ('01', '05', 'PARENT_OF', NULL), ('02', '05', 'PARENT_OF', NULL),
    ('01', '07', 'PARENT_OF', NULL), ('02', '07', 'PARENT_OF', NULL),
    -- Olusegun & Funmilayo → Tolulope, Damilola
    ('03', '08', 'PARENT_OF', NULL), ('04', '08', 'PARENT_OF', NULL),
    ('03', '10', 'PARENT_OF', NULL), ('04', '10', 'PARENT_OF', NULL),
    -- Olabisi & Akinkunle → Ayomide, Taiwo, Kehinde
    ('05', '11', 'PARENT_OF', NULL), ('06', '11', 'PARENT_OF', NULL),
    ('05', '12', 'PARENT_OF', NULL), ('06', '12', 'PARENT_OF', NULL),
    ('05', '13', 'PARENT_OF', NULL), ('06', '13', 'PARENT_OF', NULL),
    -- Tolulope & Yetunde → Ireoluwa, Darasimi
    ('08', '14', 'PARENT_OF', NULL), ('09', '14', 'PARENT_OF', NULL),
    ('08', '15', 'PARENT_OF', NULL), ('09', '15', 'PARENT_OF', NULL)
) AS edges(f, t, type, start_date);
