package com.projectlense.api.notification;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
@Table(name = "notification_events")
class NotificationEvent {
    @Id @Column(name = "event_id", length = 100) String id;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 100, nullable = false) NotificationType eventType;
    @Column(length = 36) String actorId;
    @Column(length = 50) String entityType;
    @Column(length = 100) String entityId;
    @Column(columnDefinition = "LONGTEXT", nullable = false) String eventPayload;
    @Column(length = 20, nullable = false) String processingStatus = "PENDING";
    @Column(nullable = false) int retryCount;
    @Column(nullable = false) Instant nextRetryAt;
    Instant processedAt;
    @Column(nullable = false) Instant createdAt;

    protected NotificationEvent() {}
}
