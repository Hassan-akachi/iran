package com.iran.member;

import com.iran.auth.CurrentUser;
import com.iran.common.ForbiddenException;
import com.iran.common.NotFoundException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Authorization for everything inside a family. Every family endpoint calls this first:
 *
 *     access.require(familyId, Role.EDITOR);
 *
 * Not a member at all → 404 (not 403), so outsiders can't even tell the family exists.
 * Member with too low a role → 403.
 */
@Component
public class FamilyAccess {

    private final FamilyMemberRepository members;

    public FamilyAccess(FamilyMemberRepository members) {
        this.members = members;
    }

    public FamilyMember require(UUID familyId, Role minimum) {
        FamilyMember member = members.findByFamilyIdAndUserId(familyId, CurrentUser.id())
                .orElseThrow(() -> new NotFoundException("Family " + familyId + " not found"));
        if (!member.getRole().atLeast(minimum)) {
            throw new ForbiddenException("This needs the " + minimum + " role or higher in this family");
        }
        return member;
    }
}
