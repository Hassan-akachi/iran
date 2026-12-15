package com.iran.account;

import com.iran.member.FamilyMember;
import com.iran.member.Role;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AccountRulesTest {

    static FamilyMember member(Role role, int joinedDaysAgo) {
        FamilyMember m = new FamilyMember();
        m.setUserId(UUID.randomUUID());
        m.setRole(role);
        m.setJoinedAt(OffsetDateTime.now().minusDays(joinedDaysAgo));
        return m;
    }

    @Test
    void highestRoleWinsThenLongestServing() {
        var editorOld = member(Role.EDITOR, 900);
        var adminNew = member(Role.ADMIN, 10);
        var adminOld = member(Role.ADMIN, 400);
        assertThat(AccountRules.successor(List.of(editorOld, adminNew, adminOld))).contains(adminOld);
    }

    @Test
    void anyMemberIfNoAdmins() {
        var viewer = member(Role.VIEWER, 50);
        var contributor = member(Role.CONTRIBUTOR, 5);
        assertThat(AccountRules.successor(List.of(viewer, contributor))).contains(contributor);
    }

    @Test
    void aloneMeansNoSuccessor() {
        assertThat(AccountRules.successor(List.of())).isEmpty();
    }
}
