package com.iran.notify;

import java.util.UUID;

/**
 * One message to deliver: put it in the inbox and push it to the user's devices.
 * jobId doubles as the notification id, which makes delivery safe to retry.
 */
public record ReminderJob(UUID jobId, UUID userId, UUID familyId, String kind, String title, String body, UUID eventId) {}
