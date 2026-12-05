package com.iran.relationship;

import com.iran.relationship.RelationshipDtos.RelationshipRequest;
import com.iran.relationship.RelationshipDtos.RelationshipResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/families/{familyId}/relationships")
public class RelationshipController {

    private final RelationshipService service;

    public RelationshipController(RelationshipService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RelationshipResponse create(@PathVariable UUID familyId, @Valid @RequestBody RelationshipRequest request) {
        return RelationshipResponse.from(service.create(familyId, request));
    }

    @DeleteMapping("/{relationshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID familyId, @PathVariable UUID relationshipId) {
        service.delete(familyId, relationshipId);
    }
}
