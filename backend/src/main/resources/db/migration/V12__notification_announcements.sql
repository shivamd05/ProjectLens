CREATE TABLE notification_announcements (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    message TEXT NOT NULL,
    category VARCHAR(50) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    audience VARCHAR(20) NOT NULL,
    academic_year VARCHAR(20) NULL,
    division VARCHAR(10) NULL,
    group_number INT NULL,
    status VARCHAR(20) NOT NULL,
    publish_at TIMESTAMP(6) NULL,
    expires_at TIMESTAMP(6) NULL,
    published_at TIMESTAMP(6) NULL,
    recipient_count INT NULL,
    created_by VARCHAR(36) NOT NULL,
    published_by VARCHAR(36) NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_announcement_author FOREIGN KEY (created_by) REFERENCES users(user_id),
    CONSTRAINT fk_announcement_publisher FOREIGN KEY (published_by) REFERENCES users(user_id),
    INDEX ix_announcement_due (status, publish_at)
);

CREATE TABLE notification_announcement_audience (
    announcement_id BIGINT NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (announcement_id, user_id),
    CONSTRAINT fk_announcement_audience_announcement FOREIGN KEY (announcement_id) REFERENCES notification_announcements(id) ON DELETE CASCADE,
    CONSTRAINT fk_announcement_audience_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);
