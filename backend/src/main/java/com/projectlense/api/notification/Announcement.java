package com.projectlense.api.notification;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "notification_announcements")
public class Announcement {
    public enum Audience { ALL, STUDENTS, FACULTY, DIVISION, ACADEMIC_YEAR, GROUP, USERS }
    public enum Status { DRAFT, SCHEDULED, PUBLISHED, EXPIRED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(nullable = false)
    String title;
    @Column(nullable = false, columnDefinition = "TEXT")
    String message;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 50)
    NotificationCategory category;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    NotificationPriority priority;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    Audience audience;
    @Column(name = "academic_year", length = 20)
    String academicYear;
    @Column(length = 10)
    String division;
    @Column(name = "group_number")
    Integer groupNumber;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    Status status = Status.DRAFT;
    @Column(name = "publish_at")
    Instant publishAt;
    @Column(name = "expires_at")
    Instant expiresAt;
    @Column(name = "published_at")
    Instant publishedAt;
    @Column(name = "recipient_count")
    Integer recipientCount;
    @Column(name = "created_by", nullable = false, length = 36)
    String createdBy;
    @Column(name = "published_by", length = 36)
    String publishedBy;
    @Column(name = "created_at", nullable = false)
    Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;
    @ElementCollection
    @CollectionTable(name = "notification_announcement_audience", joinColumns = @JoinColumn(name = "announcement_id"))
    @Column(name = "user_id", nullable = false, length = 36)
    Set<String> recipientIds = new LinkedHashSet<>();

    protected Announcement() {}
}
