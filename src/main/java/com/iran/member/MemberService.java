package com.iran.member;

import com.iran.auth.User;
import com.iran.auth.UserRepository;
import com.iran.common.ConflictException;
import com.iran.common.ForbiddenException;
import com.iran.common.NotFoundException;
import com.iran.member.MemberDtos.MemberResponse;
import com.iran.person.PersonRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MemberService {

    private final FamilyMemberRepository members;
    private final UserRepository users;
    private final PersonRepository persons;
    private final FamilyAccess access;

    public MemberService(FamilyMemberRepository members, UserRepository users,
                         PersonRepository persons, FamilyAccess access) {
        this.members = members;
        this.users = users;
        this.persons = persons;
        this.access = access;
    }

    /** Two queries (members, then their users) instead of one query per member. */
    @Transactional(readOnly = true)
    public List<MemberResponse> list(UUID familyId) {
        access.require(familyId, Role.VIEWER);
        List<FamilyMember> list = members.findByFamilyId(familyId);
        Map<UUID, User> byId = users.findAllById(list.stream().map(FamilyMember::getUserId).toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        return list.stream().map(m -> toResponse(m, byId.get(m.getUserId()))).toList();
    }

    @Transactional
    public MemberResponse changeRole(UUID familyId, UUID memberId, Role newRole) {
        FamilyMember actor = access.require(familyId, Role.ADMIN);
        FamilyMember target = find(familyId, memberId);
        boolean self = target.getId().equals(actor.getId());
        if (!MembershipRules.canChangeRole(actor.getRole(), target.getRole(), newRole, self)) {
            throw new ForbiddenException("You can't give " + newRole + " to this member");
        }
        target.setRole(newRole);
        return toResponse(target, users.findById(target.getUserId()).orElse(null));
    }

    /** Admins remove others; anyone (except the owner) can remove themself, i.e. leave. */
    @Transactional
    public void remove(UUID familyId, UUID memberId) {
        FamilyMember actor = access.require(familyId, Role.VIEWER);
        FamilyMember target = find(familyId, memberId);
        boolean self = target.getId().equals(actor.getId());
        if (!MembershipRules.canRemove(actor.getRole(), target.getRole(), self)) {
            throw new ForbiddenException(self ? "The owner can't leave the family" : "You can't remove this member");
        }
        members.delete(target);
    }

    /** "That's me on the tree": link your account to a person who isn't claimed yet. */
    @Transactional
    public MemberResponse claimPerson(UUID familyId, UUID personId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        persons.findByIdAndFamilyId(personId, familyId)
                .orElseThrow(() -> new NotFoundException("Person " + personId + " not found in this family"));
        if (personId.equals(me.getPersonId())) return toResponse(me, users.findById(me.getUserId()).orElse(null));
        if (members.existsByFamilyIdAndPersonId(familyId, personId)) {
            throw new ConflictException("Another account has already claimed this person");
        }
        me.setPersonId(personId);
        return toResponse(me, users.findById(me.getUserId()).orElse(null));
    }

    private FamilyMember find(UUID familyId, UUID memberId) {
        return members.findByIdAndFamilyId(memberId, familyId)
                .orElseThrow(() -> new NotFoundException("Member " + memberId + " not found"));
    }

    private static MemberResponse toResponse(FamilyMember m, User u) {
        return new MemberResponse(m.getId(), m.getUserId(), u == null ? null : u.getDisplayName(),
                m.getRole(), m.getPersonId(), m.getJoinedAt());
    }
}
