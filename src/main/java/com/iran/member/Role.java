package com.iran.member;

/**
 * Roles inside ONE family, lowest to highest. A user can be OWNER of their own family
 * and VIEWER in their in-laws' family at the same time.
 *
 * VIEWER       read the tree, profiles, memories
 * CONTRIBUTOR  + add memories (v0.2 memories), suggest edits
 * EDITOR       + add/edit people and relationships
 * ADMIN        + invite people, change roles, remove members
 * OWNER        + delete the family, manage admins (exactly one owner)
 */
public enum Role {
    VIEWER(1),
    CONTRIBUTOR(2),
    EDITOR(3),
    ADMIN(4),
    OWNER(5);

    private final int rank;

    Role(int rank) {
        this.rank = rank;
    }

    public boolean atLeast(Role other) {
        return rank >= other.rank;
    }
}
