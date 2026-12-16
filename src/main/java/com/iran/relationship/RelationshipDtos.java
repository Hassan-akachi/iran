package com.iran.relationship;

import com.iran.kinship.ParentKind;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public final class RelationshipDtos {

    private RelationshipDtos() {}

    /**
     * parentKind: PARENT_OF only, defaults to BIRTH.
     * endDate / endReason: SPOUSE_OF only (a divorce, separation or a partner's death).
     */
    public record RelationshipRequest(
            @NotNull UUID fromPersonId,
            @NotNull UUID toPersonId,
            @NotNull RelationshipType type,
            LocalDate startDate,
            LocalDate endDate,
            ParentKind parentKind,
            EndReason endReason) {

        /** The old four-field shape, still used by tests and the GEDCOM importer. */
        public RelationshipRequest(UUID fromPersonId, UUID toPersonId, RelationshipType type,
                                   LocalDate startDate, LocalDate endDate) {
            this(fromPersonId, toPersonId, type, startDate, endDate, null, null);
        }
    }

    /** PUT: replaces the details of an existing link (who it joins can't change: delete and re-add). */
    public record RelationshipUpdate(LocalDate startDate, LocalDate endDate, ParentKind parentKind, EndReason endReason) {}

    public record RelationshipResponse(
            UUID id, UUID fromPersonId, UUID toPersonId, RelationshipType type,
            LocalDate startDate, LocalDate endDate, ParentKind parentKind, EndReason endReason) {

        public static RelationshipResponse from(Relationship r) {
            return new RelationshipResponse(r.getId(), r.getFromPersonId(), r.getToPersonId(), r.getType(),
                    r.getStartDate(), r.getEndDate(), r.getParentKind(), r.getEndReason());
        }
    }
}
