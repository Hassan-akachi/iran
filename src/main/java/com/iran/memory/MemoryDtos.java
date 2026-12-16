package com.iran.memory;

import com.iran.media.MediaKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class MemoryDtos {

    private MemoryDtos() {}

    /** A file the app already uploaded to Cloudinary (publicId comes from Cloudinary's response). */
    public record MediaInput(
            @NotBlank @Size(max = 255) String publicId,
            @NotNull MediaKind kind,
            /** "authenticated" when the app uploaded it protected (v0.20+); null/"upload" from older apps. */
            @jakarta.validation.constraints.Pattern(regexp = "upload|authenticated") String delivery) {

        public MediaInput(String publicId, MediaKind kind) {
            this(publicId, kind, null);
        }
    }

    public record MemoryRequest(
            @NotNull MemoryScope scope,
            Integer generation,
            @NotBlank @Size(max = 160) String title,
            @Size(max = 5000) String story,
            @PastOrPresent LocalDate memoryDate,
            @Size(max = 160) String place,
            @Size(max = 50) List<UUID> personIds,
            @Valid @Size(max = 10) List<MediaInput> media,
            /** Send back the version you loaded when updating; ignored on create. */
            Integer version,
            /** Who may see it. Null on create = FAMILY; null on update = keep as it is. */
            Audience audience,
            /** NUCLEAR / EXTENDED: whose household. Null = the writer's own profile. */
            UUID audienceAnchorId,
            /** PEOPLE: who may see it (the writer always can). */
            @Size(max = 100) List<UUID> viewerPersonIds) {}

    public record MediaResponse(UUID id, MediaKind kind, String url, String thumbnailUrl) {}

    public record MemoryResponse(
            UUID id,
            MemoryScope scope,
            Integer generation,
            String title,
            String story,
            LocalDate memoryDate,
            String place,
            List<UUID> personIds,
            List<MediaResponse> media,
            UUID createdBy,
            String createdByName,
            boolean canEdit,
            OffsetDateTime createdAt,
            int version,
            Audience audience,
            UUID audienceAnchorId,
            List<UUID> viewerPersonIds,
            /** Only the writer may change who sees it. */
            boolean canChangeAudience) {}

    /** PUT /memories/{id}/audience: change only who may see it, nothing else. */
    public record AudienceRequest(
            @NotNull Audience audience,
            UUID audienceAnchorId,
            @Size(max = 100) List<UUID> viewerPersonIds) {}

    /** One person in an audience preview: "Mama Abike · has an account". */
    public record AudienceMember(UUID personId, String name, boolean hasAccount) {}

    /** "Who will see this?" shown before saving. */
    public record AudiencePreview(Audience audience, UUID anchorPersonId, List<AudienceMember> members) {}

    /** nextCursor is null on the last page. */
    public record MemoryPage(List<MemoryResponse> items, String nextCursor) {}

    /** One generation's album card: "Gen 2 · 6 people · 3 memories". */
    public record GenerationAlbum(int generation, long people, long memories) {}
}
