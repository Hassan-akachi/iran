-- V18: who may SEE a memory (its audience), kept apart from who it is ABOUT (memory_people).
--
-- audience:
--   FAMILY    every member of the family (what every memory was before this migration)
--   NUCLEAR   the anchor person's household: them, their current spouse(s) and their children
--   EXTENDED  the anchor, their parents, children, siblings and current spouse(s)
--   PEOPLE    only the people listed in memory_viewers
-- The writer always sees their own memory. Groups are worked out from the tree when someone
-- reads, so a baby added to the tree next year joins their parents' NUCLEAR memories.

ALTER TABLE memories
    ADD COLUMN audience VARCHAR(10) NOT NULL DEFAULT 'FAMILY'
        CHECK (audience IN ('FAMILY', 'NUCLEAR', 'EXTENDED', 'PEOPLE')),
    -- Whose household NUCLEAR/EXTENDED means. If that person is removed from the tree the anchor
    -- becomes NULL and the memory falls back to "only the writer" (fail closed, never open).
    ADD COLUMN audience_anchor UUID REFERENCES persons(id) ON DELETE SET NULL;

-- The chosen people for PEOPLE memories. A person without an account yet gets access
-- when they join and claim their profile.
CREATE TABLE memory_viewers (
    memory_id  UUID NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    person_id  UUID NOT NULL REFERENCES persons(id)  ON DELETE CASCADE,
    PRIMARY KEY (memory_id, person_id)
);
CREATE INDEX idx_memory_viewers_person ON memory_viewers (person_id);
