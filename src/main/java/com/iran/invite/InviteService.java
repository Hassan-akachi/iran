package com.iran.invite;

import com.iran.auth.CurrentUser;
import com.iran.common.ConflictException;
import com.iran.common.DomainRuleException;
import com.iran.common.ForbiddenException;
import com.iran.common.NotFoundException;
import com.iran.family.Family;
import com.iran.family.FamilyDtos.MyFamilyResponse;
import com.iran.family.FamilyRepository;
import com.iran.invite.InviteDtos.CreateInviteRequest;
import com.iran.invite.InviteDtos.InvitePreview;
import com.iran.invite.InviteDtos.InviteResponse;
import com.iran.member.FamilyAccess;
import com.iran.member.FamilyMember;
import com.iran.member.FamilyMemberRepository;
import com.iran.member.MembershipRules;
import com.iran.member.Role;
import com.iran.person.Person;
import com.iran.person.PersonRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class InviteService {

    private final InviteRepository invites;
    private final FamilyMemberRepository members;
    private final FamilyRepository families;
    private final PersonRepository persons;
    private final FamilyAccess access;

    public InviteService(InviteRepository invites, FamilyMemberRepository members, FamilyRepository families,
                         PersonRepository persons, FamilyAccess access) {
        this.invites = invites;
        this.members = members;
        this.families = families;
        this.persons = persons;
        this.access = access;
    }

    @Transactional
    public InviteResponse create(UUID familyId, CreateInviteRequest req) {
        FamilyMember actor = access.require(familyId, Role.ADMIN);
        if (!MembershipRules.canInvite(actor.getRole(), req.role())) {
            throw new ForbiddenException("You can't invite someone as " + req.role());
        }
        if (req.personId() != null) {
            persons.findByIdAndFamilyId(req.personId(), familyId)
                    .orElseThrow(() -> new NotFoundException("Person " + req.personId() + " not found in this family"));
            if (members.existsByFamilyIdAndPersonId(familyId, req.personId())) {
                throw new ConflictException("That person has already been claimed by an account");
            }
        }

        Invite invite = new Invite();
        invite.setFamilyId(familyId);
        invite.setCode(uniqueCode());
        invite.setRole(req.role());
        invite.setPersonId(req.personId());
        invite.setCreatedBy(actor.getUserId());
        invite.setExpiresAt(OffsetDateTime.now().plusDays(req.expiresInDays() == null ? 7 : req.expiresInDays()));
        invite.setMaxUses(req.maxUses() == null ? 1 : req.maxUses());
        return InviteResponse.from(invites.save(invite), OffsetDateTime.now());
    }

    @Transactional(readOnly = true)
    public List<InviteResponse> list(UUID familyId) {
        access.require(familyId, Role.ADMIN);
        OffsetDateTime now = OffsetDateTime.now();
        return invites.findByFamilyIdOrderByCreatedAtDesc(familyId).stream()
                .map(i -> InviteResponse.from(i, now)).toList();
    }

    @Transactional
    public void revoke(UUID familyId, UUID inviteId) {
        access.require(familyId, Role.ADMIN);
        Invite invite = invites.findByIdAndFamilyId(inviteId, familyId)
                .orElseThrow(() -> new NotFoundException("Invite " + inviteId + " not found"));
        invite.setRevoked(true);
    }

    /** Any logged-in user with the code can preview it; that's the point of a code. */
    @Transactional(readOnly = true)
    public InvitePreview preview(String rawCode) {
        Invite invite = invites.findByCode(InviteCodes.normalize(rawCode))
                .orElseThrow(() -> new NotFoundException("Invite code not found"));
        Family family = families.findById(invite.getFamilyId())
                .orElseThrow(() -> new NotFoundException("Invite code not found"));
        String personName = invite.getPersonId() == null ? null
                : persons.findById(invite.getPersonId()).map(Person::displayName).orElse(null);
        return new InvitePreview(family.getName(), invite.getRole(), personName, invite.status(OffsetDateTime.now()));
    }

    @Transactional
    public MyFamilyResponse accept(String rawCode) {
        UUID userId = CurrentUser.id();
        Invite invite = invites.findByCodeForUpdate(InviteCodes.normalize(rawCode))
                .orElseThrow(() -> new NotFoundException("Invite code not found"));

        String status = invite.status(OffsetDateTime.now());
        if (!status.equals("ACTIVE")) {
            throw new DomainRuleException("This invite can't be used anymore (" + status.toLowerCase().replace('_', ' ') + ")");
        }
        if (members.findByFamilyIdAndUserId(invite.getFamilyId(), userId).isPresent()) {
            throw new ConflictException("You're already a member of this family");
        }

        FamilyMember member = new FamilyMember(invite.getFamilyId(), userId, invite.getRole());
        // Claim the person the invite was made for, unless someone claimed them in the meantime.
        if (invite.getPersonId() != null && !members.existsByFamilyIdAndPersonId(invite.getFamilyId(), invite.getPersonId())) {
            member.setPersonId(invite.getPersonId());
        }
        members.save(member);
        invite.setUses(invite.getUses() + 1);

        Family family = families.findById(invite.getFamilyId()).orElseThrow();
        return new MyFamilyResponse(family.getId(), family.getName(), member.getRole(), member.getPersonId());
    }

    private String uniqueCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = InviteCodes.generate();
            if (!invites.existsByCode(code)) return code;
        }
        throw new IllegalStateException("Could not generate a unique invite code");
    }
}
