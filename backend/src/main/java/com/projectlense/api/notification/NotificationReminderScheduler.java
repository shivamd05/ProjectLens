package com.projectlense.api.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Component
class NotificationReminderScheduler {
    private final List<NotificationDeadlineSource> sources;
    private final NotificationService notifications;
    private final ZoneId zone;
    private final List<Integer> offsets;

    NotificationReminderScheduler(List<NotificationDeadlineSource> sources, NotificationService notifications,
            @Value("${projectlense.notifications.timezone:Asia/Kolkata}") String timezone,
            @Value("${projectlense.notifications.reminder-days:7,3,1,0}") List<Integer> offsets) {
        this.sources = sources;
        this.notifications = notifications;
        this.zone = ZoneId.of(timezone);
        this.offsets = offsets;
    }

    @Scheduled(cron = "${projectlense.notifications.reminder-cron:0 0 * * * *}",
               zone = "${projectlense.notifications.timezone:Asia/Kolkata}")
    void sendReminders() {
        LocalDate today = LocalDate.now(zone);
        for (var source : sources)
            for (var deadline : source.pendingDeadlines(today)) queueReminder(today, deadline);
    }

    private void queueReminder(LocalDate today, NotificationDeadlineSource.Deadline deadline) {
        long remaining = ChronoUnit.DAYS.between(today, deadline.dueOn());
        if (remaining >= 0 && (remaining > Integer.MAX_VALUE || !offsets.contains((int) remaining))) return;
        boolean missed = remaining < 0;
        var type = missed ? NotificationType.DEADLINE_MISSED : NotificationType.DEADLINE_REMINDER;
        var category = missed ? NotificationCategory.DEADLINE : deadline.category();
        var text = switch ((int) Math.max(remaining, -1)) {
            case -1 -> "The deadline for " + deadline.actionLabel() + " was " + deadline.dueOn() + ".";
            case 0 -> deadline.actionLabel() + " is due today.";
            case 1 -> deadline.actionLabel() + " is due tomorrow.";
            default -> deadline.actionLabel() + " is due in " + remaining + " days.";
        };
        for (String recipient : deadline.recipientIds()) {
            String key = deadline.workflowKey() + "|" + deadline.entityId() + "|" + deadline.dueOn()
                    + "|" + (missed ? "missed" : remaining) + "|" + recipient;
            String id = "reminder-" + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
            notifications.users(id, type, List.of(recipient), null, missed ? "Deadline missed" : "Upcoming deadline",
                    text, deadline.actionSuffix(), type.priority, category,
                    missed ? null : today.plusDays(1).atStartOfDay(zone).toInstant());
        }
    }
}
