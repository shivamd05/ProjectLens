package com.projectlense.api.notification;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
@Table(name = "notifications", uniqueConstraints = @UniqueConstraint(columnNames = {"event_id", "recipient_id"}))
class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "event_id", length = 100, nullable = false) String eventId;
    @Column(name = "recipient_id", length = 36, nullable = false) String recipientId;
    @Column(name = "sender_id", length = 36) String senderId;
    @Column(name = "recipient_role", length = 20, nullable = false) String recipientRole;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "notification_type", length = 100, nullable = false) NotificationType type;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50, nullable = false) NotificationCategory category;
    @Column(nullable = false) String title;
    @Column(columnDefinition = "TEXT", nullable = false) String message;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20, nullable = false) NotificationPriority priority;
    @Column(name = "group_id") Integer groupId;
    @Column(name = "project_id", length = 64) String projectId;
    @Column(name = "reference_type", length = 50) String referenceType;
    @Column(name = "reference_id", length = 100) String referenceId;
    @Column(name = "action_url", length = 500) String actionUrl;
    @Column(name = "is_read", nullable = false) boolean read;
    Instant readAt;
    @Column(name = "is_archived", nullable = false) boolean archived;
    Instant archivedAt;
    @Column(nullable = false) Instant createdAt;
    @Column(nullable = false) Instant updatedAt;

    protected Notification() {}
}
