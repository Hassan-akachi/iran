package com.iran.notify;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * iran.fcm.* from FCM_PROJECT_ID and FCM_SERVICE_ACCOUNT.
 * serviceAccount = the Firebase service-account JSON (raw, or base64 of it). Leave empty to run
 * without push notifications: reminders still land in the in-app inbox.
 */
@ConfigurationProperties("iran.fcm")
public record FcmProperties(String projectId, String serviceAccount) {}
