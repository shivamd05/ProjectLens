package com.projectlense.api.notification;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
@Table(name = "notification_preferences", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "category"}))
class NotificationPreference {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(length = 36, nullable = false) String userId;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50, nullable = false) NotificationCategory category;
    @Column(nullable = false) boolean inAppEnabled = true;
    @Column(nullable = false) boolean emailEnabled;
    @Column(nullable = false) boolean reminderEnabled = true;
    @Column(nullable = false) Instant createdAt;
    @Column(nullable = false) Instant updatedAt;

    protected NotificationPreference() {}
}
