package com.iran.health;

import jakarta.validation.constraints.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class HealthDtos {

    private HealthDtos() {}

    public record RecordRequest(
            @NotNull HealthCategory category,
            @NotBlank @Size(max = 120) String name,
            @Size(max = 2000) String details,
            @Min(1800) @Max(2200) Integer sinceYear,
            Boolean hereditary,
            Visibility visibility,
            Integer version // send back the version you loaded; a stale one gets 409
    ) {}

    public record RecordResponse(
            UUID id, HealthCategory category, String name, String details, Integer sinceYear,
            boolean hereditary, Visibility visibility, String createdByName, boolean canEdit,
            int version, OffsetDateTime updatedAt) {}

    public record PatternRelative(UUID personId, String name, String relation) {}

    public record Pattern(String condition, List<PatternRelative> relatives) {}

    /** Odds for a couple's children, shown when both genotypes are visible to you. */
    public record CoupleGenotype(UUID spouseId, String spouseName, String spouseGenotype,
                                 Map<String, Integer> childOdds, int sickleCellPercent) {}

    public record HealthSummary(
            UUID personId,
            String personName,
            boolean isMe,
            boolean claimed,       // someone has claimed this profile
            boolean canAdd,
            String genotype,       // null when unknown or hidden from you
            String bloodGroup,
            List<RecordResponse> records,
            List<Pattern> patterns,
            List<CoupleGenotype> couples) {}
}
