package com.iran.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Delivers one job: inbox entry first, then a push to every device the user has registered.
 * Safe to retry: the inbox entry's id is the job id, so a retry never creates a second one.
 * Throwing tells the queue to retry later.
 */
@Service
public class ReminderDelivery {

    private static final Logger log = LoggerFactory.getLogger(ReminderDelivery.class);

    private final NotificationRepository notifications;
    private final DeviceTokenRepository devices;
    private final FcmClient fcm;

    public ReminderDelivery(NotificationRepository notifications, DeviceTokenRepository devices, FcmClient fcm) {
        this.notifications = notifications;
        this.devices = devices;
        this.fcm = fcm;
    }

    @Transactional
    public void deliver(ReminderJob job) {
        if (!notifications.existsById(job.jobId())) {
            Notification n = new Notification();
            n.setId(job.jobId());
            n.setUserId(job.userId());
            n.setFamilyId(job.familyId());
            n.setKind(job.kind());
            n.setTitle(job.title());
            n.setBody(job.body());
            n.setEventId(job.eventId());
            notifications.save(n);
        }

        if (!fcm.enabled()) return; // inbox only until Firebase is configured

        Map<String, String> data = new HashMap<>();
        data.put("kind", job.kind());
        if (job.familyId() != null) data.put("familyId", job.familyId().toString());
        if (job.eventId() != null) data.put("eventId", job.eventId().toString());

        for (DeviceToken device : devices.findByUserId(job.userId())) {
            FcmClient.Result result = fcm.send(device.getToken(), job.title(), job.body(), data);
            if (result == FcmClient.Result.INVALID_TOKEN) {
                // The app was uninstalled or the token rotated: stop sending to it.
                log.info("Removing expired device token for user {}", job.userId());
                devices.delete(device);
            }
        }
    }
}
