package com.iran.memory;

/**
 * Who may see a memory. Separate from MemoryScope and tags, which say what a memory is ABOUT.
 *
 * FAMILY    every member of the family
 * NUCLEAR   the anchor person's household: them, current spouse(s), children
 * EXTENDED  the anchor, their parents, children, siblings and current spouse(s)
 * PEOPLE    only the chosen people
 *
 * The writer always sees their own memory.
 */
public enum Audience {
    FAMILY, NUCLEAR, EXTENDED, PEOPLE
}
