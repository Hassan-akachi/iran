package com.iran.account;

import com.iran.member.FamilyMember;
import com.iran.member.Role;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Pure rules for deleting an account (unit tested). */
public final class AccountRules {

    private AccountRules() {}

    /** The words the user must type to confirm, so a stray tap can't delete an account. */
    public static final String CONFIRM_WORD = "DELETE";

    /**
     * Who becomes Owner when the Owner deletes their account: the highest role among the others,
     * then whoever joined first. Empty if they were the only member (the family is then deleted).
     */
    public static Optional<FamilyMember> successor(List<FamilyMember> others) {
        return others.stream().min(Comparator
                .comparingInt((FamilyMember m) -> -rank(m.getRole()))
                .thenComparing(FamilyMember::getJoinedAt, Comparator.nullsLast(Comparator.naturalOrder())));
    }

    static int rank(Role r) {
        return switch (r) {
            case OWNER -> 5;
            case ADMIN -> 4;
            case EDITOR -> 3;
            case CONTRIBUTOR -> 2;
            case VIEWER -> 1;
        };
    }
}
