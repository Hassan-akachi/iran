package com.iran.invite;

import com.iran.member.Role;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.UUID;

public final class InviteDtos {

    private InviteDtos() {}

    /** expiresInDays: 1–30 (default 7). maxUses: 1–50 (default 1). personId: optional. */
    public record CreateInviteRequest(
            @NotNull Role role,
            @Min(1) @Max(30) Integer expiresInDays,
            @Min(1) @Max(50) Integer maxUses,
            UUID personId) {}

    public record InviteResponse(
            UUID id, String code, Role role, UUID personId, OffsetDateTime expiresAt,
            int maxUses, int uses, String status) {

        static InviteResponse from(Invite i, OffsetDateTime now) {
            return new InviteResponse(i.getId(), i.getCode(), i.getRole(), i.getPersonId(), i.getExpiresAt(),
                    i.getMaxUses(), i.getUses(), i.status(now));
        }
    }

    /** What someone sees before accepting: "You're invited to the Ogunleye family as EDITOR". */
    public record InvitePreview(String familyName, Role role, String personName, String status) {}
}
