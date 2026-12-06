package com.iran.member;

import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.UUID;

public final class MemberDtos {

    private MemberDtos() {}

    public record MemberResponse(
            UUID id, UUID userId, String displayName, Role role, UUID personId, OffsetDateTime joinedAt) {}

    public record ChangeRoleRequest(@NotNull Role role) {}

    public record ClaimPersonRequest(@NotNull UUID personId) {}
}
