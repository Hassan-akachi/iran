package com.iran.family;

import com.iran.member.Role;
import com.iran.person.PersonDtos.PersonResponse;
import com.iran.relationship.RelationshipDtos.RelationshipResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * DTOs (data transfer objects) are what the API sends and receives.
 * We never return entities directly: DTOs keep the API stable when tables change.
 */
public final class FamilyDtos {

    private FamilyDtos() {}

    public record CreateFamilyRequest(
            @NotBlank @Size(max = 120) String name) {}

    public record FamilyResponse(UUID id, String name) {
        static FamilyResponse from(Family f) {
            return new FamilyResponse(f.getId(), f.getName());
        }
    }

    /** A family I belong to, with my role and which person I am on its tree. */
    public record MyFamilyResponse(UUID id, String name, Role myRole, UUID myPersonId) {}

    /** Everything the Flutter tree screen needs, in one call. */
    public record GraphResponse(
            FamilyResponse family,
            int generations,
            List<PersonResponse> people,
            List<RelationshipResponse> relationships) {}
}
