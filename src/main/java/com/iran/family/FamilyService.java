package com.iran.family;

import com.iran.auth.CurrentUser;
import com.iran.family.FamilyDtos.MyFamilyResponse;
import com.iran.member.FamilyAccess;
import com.iran.member.FamilyMember;
import com.iran.member.FamilyMemberRepository;
import com.iran.member.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class FamilyService {

    private final FamilyRepository families;
    private final FamilyMemberRepository members;
    private final FamilyAccess access;

    public FamilyService(FamilyRepository families, FamilyMemberRepository members, FamilyAccess access) {
        this.families = families;
        this.members = members;
        this.access = access;
    }

    /** Creating a family and making you its OWNER happen in ONE transaction: both or neither. */
    @Transactional
    public MyFamilyResponse create(String name) {
        Family family = families.save(new Family(name.trim()));
        FamilyMember owner = members.save(new FamilyMember(family.getId(), CurrentUser.id(), Role.OWNER));
        return new MyFamilyResponse(family.getId(), family.getName(), owner.getRole(), null);
    }

    /** Families the logged-in user belongs to: two queries, joined in memory. */
    @Transactional(readOnly = true)
    public List<MyFamilyResponse> mine() {
        List<FamilyMember> memberships = members.findByUserId(CurrentUser.id());
        Map<UUID, Family> byId = families.findAllById(memberships.stream().map(FamilyMember::getFamilyId).toList())
                .stream().collect(Collectors.toMap(Family::getId, Function.identity()));
        return memberships.stream()
                .filter(m -> byId.containsKey(m.getFamilyId()))
                .map(m -> new MyFamilyResponse(m.getFamilyId(), byId.get(m.getFamilyId()).getName(), m.getRole(), m.getPersonId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public MyFamilyResponse get(UUID familyId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        Family family = families.findById(familyId).orElseThrow();
        return new MyFamilyResponse(family.getId(), family.getName(), me.getRole(), me.getPersonId());
    }

    /** Only the owner. The database deletes people, relationships, members and invites (ON DELETE CASCADE). */
    @Transactional
    public void delete(UUID familyId) {
        access.require(familyId, Role.OWNER);
        families.deleteById(familyId);
    }
}
