package com.iran.member;

/**
 * Who may invite, promote or remove whom. Pure functions, no Spring and no database,
 * so every rule has a unit test (MembershipRulesTest).
 *
 * Summary:
 *  - Nobody can be invited or promoted to OWNER (ownership transfer is a separate, later feature).
 *  - Admins manage EDITOR / CONTRIBUTOR / VIEWER. Only the OWNER manages ADMINs.
 *  - Nobody changes their own role. Anyone except the owner can leave a family.
 */
public final class MembershipRules {

    private MembershipRules() {}

    public static boolean canInvite(Role actor, Role invitedRole) {
        if (!actor.atLeast(Role.ADMIN) || invitedRole == Role.OWNER) return false;
        return invitedRole != Role.ADMIN || actor == Role.OWNER;
    }

    public static boolean canChangeRole(Role actor, Role targetCurrent, Role newRole, boolean self) {
        if (self || !actor.atLeast(Role.ADMIN)) return false;
        if (targetCurrent == Role.OWNER || newRole == Role.OWNER) return false;
        boolean touchesAdmin = targetCurrent == Role.ADMIN || newRole == Role.ADMIN;
        return !touchesAdmin || actor == Role.OWNER;
    }

    public static boolean canRemove(Role actor, Role target, boolean self) {
        if (self) return target != Role.OWNER;          // leaving: everyone but the owner
        if (!actor.atLeast(Role.ADMIN) || target == Role.OWNER) return false;
        return target != Role.ADMIN || actor == Role.OWNER;
    }
}
