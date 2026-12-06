package com.iran.member;

import org.junit.jupiter.api.Test;

import static com.iran.member.MembershipRules.*;
import static com.iran.member.Role.*;
import static org.assertj.core.api.Assertions.assertThat;

class MembershipRulesTest {

    @Test
    void rolesAreOrdered() {
        assertThat(OWNER.atLeast(ADMIN)).isTrue();
        assertThat(EDITOR.atLeast(EDITOR)).isTrue();
        assertThat(VIEWER.atLeast(CONTRIBUTOR)).isFalse();
    }

    @Test
    void onlyAdminsInviteAndOnlyTheOwnerInvitesAdmins() {
        assertThat(canInvite(ADMIN, EDITOR)).isTrue();
        assertThat(canInvite(ADMIN, ADMIN)).isFalse();
        assertThat(canInvite(OWNER, ADMIN)).isTrue();
        assertThat(canInvite(OWNER, OWNER)).isFalse();
        assertThat(canInvite(EDITOR, VIEWER)).isFalse();
    }

    @Test
    void roleChanges() {
        assertThat(canChangeRole(ADMIN, VIEWER, EDITOR, false)).isTrue();
        assertThat(canChangeRole(ADMIN, EDITOR, ADMIN, false)).isFalse();  // promoting to admin: owner only
        assertThat(canChangeRole(ADMIN, ADMIN, VIEWER, false)).isFalse();  // demoting an admin: owner only
        assertThat(canChangeRole(OWNER, ADMIN, VIEWER, false)).isTrue();
        assertThat(canChangeRole(OWNER, OWNER, ADMIN, true)).isFalse();    // nobody changes their own role
        assertThat(canChangeRole(OWNER, EDITOR, OWNER, false)).isFalse();  // no second owner
        assertThat(canChangeRole(EDITOR, VIEWER, CONTRIBUTOR, false)).isFalse();
    }

    @Test
    void removingAndLeaving() {
        assertThat(canRemove(VIEWER, VIEWER, true)).isTrue();    // anyone can leave
        assertThat(canRemove(OWNER, OWNER, true)).isFalse();     // except the owner
        assertThat(canRemove(ADMIN, EDITOR, false)).isTrue();
        assertThat(canRemove(ADMIN, ADMIN, false)).isFalse();
        assertThat(canRemove(OWNER, ADMIN, false)).isTrue();
        assertThat(canRemove(EDITOR, VIEWER, false)).isFalse();
        assertThat(canRemove(ADMIN, OWNER, false)).isFalse();
    }
}
