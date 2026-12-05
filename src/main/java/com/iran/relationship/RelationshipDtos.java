package com.iran.relationship;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public final class RelationshipDtos {

    private RelationshipDtos() {}

    public record RelationshipRequest(
            @NotNull UUID fromPersonId,
            @NotNull UUID toPersonId,
            @NotNull RelationshipType type,
            LocalDate startDate,
            LocalDate endDate) {}

    public record RelationshipResponse(
            UUID id, UUID fromPersonId, UUID toPersonId, RelationshipType type,
            LocalDate startDate, LocalDate endDate) {

        public static RelationshipResponse from(Relationship r) {
            return new RelationshipResponse(r.getId(), r.getFromPersonId(), r.getToPersonId(), r.getType(),
                    r.getStartDate(), r.getEndDate());
        }
    }
}
