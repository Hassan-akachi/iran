-- V16: real-world family structures.
--
-- parent_kind (PARENT_OF only): BIRTH, ADOPTIVE or FOSTER. Existing links were all recorded as
--   plain parents, so they become BIRTH. Up to two parents of EACH kind per child (checked in
--   RelationshipService), so an adopted child can keep their birth parents on the tree.
-- end_reason (SPOUSE_OF only): DIVORCED, SEPARATED or WIDOWED, alongside end_date.
-- Several SPOUSE_OF links per person were always allowed (polygamous marriages, remarriage).

ALTER TABLE relationships ADD COLUMN parent_kind VARCHAR(10);
ALTER TABLE relationships ADD COLUMN end_reason  VARCHAR(10);

UPDATE relationships SET parent_kind = 'BIRTH' WHERE type = 'PARENT_OF';

-- "IS NOT NULL" matters: NULL IN (...) is unknown, and a CHECK lets unknown through.
ALTER TABLE relationships ADD CONSTRAINT ck_rel_parent_kind CHECK (
    (type = 'PARENT_OF' AND parent_kind IS NOT NULL AND parent_kind IN ('BIRTH', 'ADOPTIVE', 'FOSTER'))
    OR (type = 'SPOUSE_OF' AND parent_kind IS NULL));

ALTER TABLE relationships ADD CONSTRAINT ck_rel_end_reason CHECK (
    end_reason IS NULL OR (type = 'SPOUSE_OF' AND end_reason IN ('DIVORCED', 'SEPARATED', 'WIDOWED')));

-- New rows only (NOT VALID): don't fail the migration on any odd dates already stored.
ALTER TABLE relationships ADD CONSTRAINT ck_rel_dates
    CHECK (end_date IS NULL OR start_date IS NULL OR end_date >= start_date) NOT VALID;
