package com.iran.notify;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class NotifyDtos {

    private NotifyDtos() {}

    public record DeviceRequest(
            @NotBlank @Size(max = 512) String token,
            @NotNull @Pattern(regexp = "ANDROID|IOS|WEB") String platform) {}

    /**
     * timeZone: an IANA name such as Africa/Lagos or Europe/London.
     * emailReminders / weeklyDigest may be left out (older app versions): they then stay as they are.
     */
    public record ReminderSettings(
            @NotNull Boolean enabled,
            @NotNull @Min(0) @Max(14) Integer daysBefore,
            @NotNull @Min(0) @Max(23) Integer hour,
            @NotBlank @Size(max = 40) String timeZone,
            Boolean emailReminders,
            Boolean weeklyDigest) {}

    public record NotificationResponse(UUID id, UUID familyId, String kind, String title, String body,
                                       UUID eventId, OffsetDateTime createdAt, boolean read) {
        static NotificationResponse from(Notification n) {
            return new NotificationResponse(n.getId(), n.getFamilyId(), n.getKind(), n.getTitle(), n.getBody(),
                    n.getEventId(), n.getCreatedAt(), n.getReadAt() != null);
        }
    }

    public record Inbox(long unread, List<NotificationResponse> items) {}
}
