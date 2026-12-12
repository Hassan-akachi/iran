package com.iran.family;

import com.iran.auth.CurrentUser;
import com.iran.common.ForbiddenException;
import com.iran.family.FamilyDtos.FamilyRequest;
import com.iran.family.FamilyDtos.MyFamilyResponse;
import com.iran.media.CloudinaryService;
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
    private final CloudinaryService cloudinary;

    public FamilyService(FamilyRepository families, FamilyMemberRepository members, FamilyAccess access,
                         CloudinaryService cloudinary) {
        this.families = families;
        this.members = members;
        this.access = access;
        this.cloudinary = cloudinary;
    }

    /** Creating a family and making you its OWNER happen in ONE transaction: both or neither. */
    @Transactional
    public MyFamilyResponse create(FamilyRequest req) {
        UUID me = CurrentUser.id();
        Family family = new Family(req.name().trim());
        family.setCreatedBy(me);
        applyDetails(family, req, false); // no logo yet: uploads go into the family's own folder
        families.save(family);
        FamilyMember owner = members.save(new FamilyMember(family.getId(), me, Role.OWNER));
        return MyFamilyResponse.of(family, owner.getRole(), null);
    }

    /** Edit name, description, origin, motto and logo: ADMIN or OWNER. */
    @Transactional
    public MyFamilyResponse update(UUID familyId, FamilyRequest req) {
        FamilyMember me = access.require(familyId, Role.ADMIN);
        Family family = families.findById(familyId).orElseThrow();
        family.setName(req.name().trim());
        applyDetails(family, req, true);
        return MyFamilyResponse.of(family, me.getRole(), me.getPersonId());
    }

    /** Families the logged-in user belongs to: two queries, joined in memory. */
    @Transactional(readOnly = true)
    public List<MyFamilyResponse> mine() {
        List<FamilyMember> memberships = members.findByUserId(CurrentUser.id());
        Map<UUID, Family> byId = families.findAllById(memberships.stream().map(FamilyMember::getFamilyId).toList())
                .stream().collect(Collectors.toMap(Family::getId, Function.identity()));
        return memberships.stream()
                .filter(m -> byId.containsKey(m.getFamilyId()))
                .map(m -> MyFamilyResponse.of(byId.get(m.getFamilyId()), m.getRole(), m.getPersonId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public MyFamilyResponse get(UUID familyId) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        return MyFamilyResponse.of(families.findById(familyId).orElseThrow(), me.getRole(), me.getPersonId());
    }

    /** Only the owner. The database deletes people, relationships, members and invites (ON DELETE CASCADE). */
    @Transactional
    public void delete(UUID familyId) {
        access.require(familyId, Role.OWNER);
        families.deleteById(familyId);
    }

    private void applyDetails(Family f, FamilyRequest req, boolean allowLogo) {
        f.setDescription(blankToNull(req.description()));
        f.setOriginLocation(blankToNull(req.originLocation()));
        f.setMotto(blankToNull(req.motto()));

        String logo = blankToNull(req.logoPublicId());
        if (logo == null || !allowLogo) {
            f.setLogoPublicId(null);
            f.setLogoUrl(null);
        } else if (!logo.equals(f.getLogoPublicId())) {
            if (!cloudinary.belongsToFamily(logo, f.getId())) {
                throw new ForbiddenException("That logo was not uploaded for this family");
            }
            f.setLogoPublicId(logo);
            f.setLogoUrl(cloudinary.logoUrl(logo));
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
