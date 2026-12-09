package com.projectlense.api.notification;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public final class NotificationDtos {
    private NotificationDtos() {}

    public enum Status { ALL, UNREAD, ARCHIVED }
    public record Item(long id, NotificationType type, NotificationCategory category, String title,
                       String message, NotificationPriority priority, String actionUrl,
                       boolean read, boolean archived, Instant createdAt, Instant readAt, Instant archivedAt) {
        static Item from(Notification n) {
            return new Item(n.id, n.type, n.category, n.title, n.message, n.priority, n.actionUrl,
                    n.read, n.archived, n.createdAt, n.readAt, n.archivedAt);
        }
    }
    public record Preference(@NotNull NotificationCategory category, boolean inAppEnabled,
                             boolean reminderEnabled, boolean emailEnabled, boolean essential) {}
    public record Count(long count) {}
}
