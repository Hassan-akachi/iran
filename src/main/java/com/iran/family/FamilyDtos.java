package com.iran.family;

import com.iran.member.Role;
import com.iran.person.PersonDtos.PersonResponse;
import com.iran.relationship.RelationshipDtos.RelationshipResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * DTOs (data transfer objects) are what the API sends and receives.
 * We never return entities directly: DTOs keep the API stable when tables change.
 */
public final class FamilyDtos {

    private FamilyDtos() {}

    /** Used to create (POST) and to edit (PUT, ADMIN+) a family. Only name is required. */
    public record FamilyRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 2000) String description,
            @Size(max = 160) String originLocation,
            @Size(max = 200) String motto,
            /** Cloudinary public_id of an uploaded logo; null removes it. */
            @Size(max = 255) String logoPublicId) {}

    public record FamilyResponse(UUID id, String name, String description, String originLocation,
                                 String motto, String logoUrl, UUID createdBy, OffsetDateTime createdAt) {
        static FamilyResponse from(Family f) {
            return new FamilyResponse(f.getId(), f.getName(), f.getDescription(), f.getOriginLocation(),
                    f.getMotto(), f.getLogoUrl(), f.getCreatedBy(), f.getCreatedAt());
        }
    }

    /** A family I belong to, with my role and which person I am on its tree. */
    public record MyFamilyResponse(UUID id, String name, String description, String originLocation, String motto,
                                   String logoPublicId, String logoUrl, Role myRole, UUID myPersonId) {
        public static MyFamilyResponse of(Family f, Role myRole, UUID myPersonId) {
            return new MyFamilyResponse(f.getId(), f.getName(), f.getDescription(), f.getOriginLocation(),
                    f.getMotto(), f.getLogoPublicId(), f.getLogoUrl(), myRole, myPersonId);
        }
    }

    /** Everything the Flutter tree screen needs, in one call. */
    public record GraphResponse(
            FamilyResponse family,
            int generations,
            List<PersonResponse> people,
            List<RelationshipResponse> relationships) {}
}
