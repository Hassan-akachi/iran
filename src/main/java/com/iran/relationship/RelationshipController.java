package com.iran.relationship;

import com.iran.member.FamilyAccess;
import com.iran.member.Role;
import com.iran.relationship.RelationshipDtos.RelationshipRequest;
import com.iran.relationship.RelationshipDtos.RelationshipResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Changing who is related to whom needs EDITOR. */
@RestController
@RequestMapping("/api/v1/families/{familyId}/relationships")
public class RelationshipController {

    private final RelationshipService service;
    private final FamilyAccess access;

    public RelationshipController(RelationshipService service, FamilyAccess access) {
        this.service = service;
        this.access = access;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RelationshipResponse create(@PathVariable UUID familyId, @Valid @RequestBody RelationshipRequest request) {
        access.require(familyId, Role.EDITOR);
        return RelationshipResponse.from(service.create(familyId, request));
    }

    /** Change a link's details: wedding date, divorce/widowhood, or birth/adoptive/foster. */
    @PutMapping("/{relationshipId}")
    public RelationshipResponse update(@PathVariable UUID familyId, @PathVariable UUID relationshipId,
                                       @RequestBody RelationshipDtos.RelationshipUpdate request) {
        access.require(familyId, Role.EDITOR);
        return RelationshipResponse.from(service.update(familyId, relationshipId, request));
    }

    @DeleteMapping("/{relationshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID familyId, @PathVariable UUID relationshipId) {
        access.require(familyId, Role.EDITOR);
        service.delete(familyId, relationshipId);
    }
}
