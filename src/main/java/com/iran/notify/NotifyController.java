package com.iran.notify;

import com.iran.auth.CurrentUser;
import com.iran.auth.User;
import com.iran.auth.UserRepository;
import com.iran.common.DomainRuleException;
import com.iran.common.UnauthorizedException;
import com.iran.notify.NotifyDtos.DeviceRequest;
import com.iran.notify.NotifyDtos.Inbox;
import com.iran.notify.NotifyDtos.NotificationResponse;
import com.iran.notify.NotifyDtos.ReminderSettings;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.DateTimeException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

/** Everything about "my" notifications: devices, reminder settings, inbox. */
@RestController
@RequestMapping("/api/v1/me")
public class NotifyController {

    private final UserRepository users;
    private final DeviceTokenRepository devices;
    private final NotificationRepository notifications;
    private final ReminderQueue queue;
    private final FcmClient fcm;

    public NotifyController(UserRepository users, DeviceTokenRepository devices, NotificationRepository notifications,
                            ReminderQueue queue, FcmClient fcm) {
        this.users = users;
        this.devices = devices;
        this.notifications = notifications;
        this.queue = queue;
        this.fcm = fcm;
    }

    // ---------- devices ----------

    /** Called by the app after login and whenever Firebase gives it a new token. Upsert: safe to repeat. */
    @PostMapping("/devices")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void registerDevice(@Valid @RequestBody DeviceRequest req) {
        UUID me = CurrentUser.id();
        DeviceToken device = devices.findByToken(req.token()).orElseGet(DeviceToken::new);
        device.setToken(req.token());
        device.setUserId(me); // a shared phone moves to whoever logged in last
        device.setPlatform(req.platform());
        device.setLastSeenAt(OffsetDateTime.now());
        devices.save(device);
    }

    /** Called on logout so the phone stops getting this account's reminders. */
    @PostMapping("/devices/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void removeDevice(@Valid @RequestBody DeviceRequest req) {
        devices.findByToken(req.token())
                .filter(d -> d.getUserId().equals(CurrentUser.id()))
                .ifPresent(devices::delete);
    }

    // ---------- reminder settings ----------

    @GetMapping("/reminder-settings")
    public ReminderSettings settings() {
        User u = me();
        return new ReminderSettings(u.isRemindersEnabled(), u.getReminderDaysBefore(), u.getReminderHour(), u.getTimeZone(),
                u.isEmailReminders(), u.isWeeklyDigest());
    }

    @PutMapping("/reminder-settings")
    @Transactional
    public ReminderSettings updateSettings(@Valid @RequestBody ReminderSettings req) {
        try {
            ZoneId.of(req.timeZone());
        } catch (DateTimeException e) {
            throw new DomainRuleException("Unknown time zone: " + req.timeZone());
        }
        User u = me();
        u.setRemindersEnabled(req.enabled());
        u.setReminderDaysBefore(req.daysBefore());
        u.setReminderHour(req.hour());
        u.setTimeZone(req.timeZone());
        if (req.emailReminders() != null) u.setEmailReminders(req.emailReminders());
        if (req.weeklyDigest() != null) u.setWeeklyDigest(req.weeklyDigest());
        return settings();
    }

    // ---------- inbox ----------

    /** The 50 most recent notifications, plus how many are unread (for the bell badge). */
    @GetMapping("/notifications")
    @Transactional(readOnly = true)
    public Inbox inbox() {
        UUID me = CurrentUser.id();
        return new Inbox(notifications.countByUserIdAndReadAtIsNull(me),
                notifications.findByUserIdOrderByCreatedAtDesc(me, PageRequest.of(0, 50)).stream()
                        .map(NotificationResponse::from).toList());
    }

    @PostMapping("/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void readAll() {
        notifications.markAllRead(CurrentUser.id(), OffsetDateTime.now());
    }

    /** Sends yourself a test notification now: the quickest way to check Firebase is set up. */
    @PostMapping("/notifications/test")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public String test() {
        queue.enqueue(new ReminderJob(UUID.randomUUID(), CurrentUser.id(), null, "TEST",
                "Ìran test notification", "If you can read this on your phone, reminders work.", null));
        return fcm.enabled() ? "Queued: check your phone and the inbox"
                : "Queued to the inbox only: set FCM_SERVICE_ACCOUNT on the server for push notifications";
    }

    private User me() {
        return users.findById(CurrentUser.id()).orElseThrow(() -> new UnauthorizedException("Account no longer exists"));
    }
}
