package com.iran.memory;

import com.iran.member.Role;

/** Pure rules, unit-tested in MemoryRulesTest. */
public final class MemoryRules {

    private MemoryRules() {}

    /** Contributors can add memories. */
    public static boolean canCreate(Role role) {
        return role.atLeast(Role.CONTRIBUTOR);
    }

    /** You can edit or delete your own memories; editors and above can edit or delete anyone's. */
    public static boolean canEdit(Role role, boolean isCreator) {
        return role.atLeast(Role.EDITOR) || (isCreator && role.atLeast(Role.CONTRIBUTOR));
    }

    /**
     * Returns null when the scope/generation/people combination is valid, else the problem.
     * maxGeneration = the deepest generation on the family tree right now.
     */
    public static String validate(MemoryScope scope, Integer generation, int taggedPeople, int maxGeneration) {
        return switch (scope) {
            case PERSONAL -> taggedPeople == 0 ? "A personal memory must tag at least one person" : null;
            case GENERATION -> {
                if (generation == null) yield "A generation memory needs a generation number";
                if (generation < 1 || generation > maxGeneration) {
                    yield "Generation must be between 1 and " + maxGeneration;
                }
                yield null;
            }
            case FAMILY -> null;
        };
    }
}
