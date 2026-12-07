CREATE TABLE student_group_approvals (
    approval_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    allocation_id BIGINT NOT NULL,
    student_user_id VARCHAR(36) NOT NULL,
    status VARCHAR(16) NOT NULL,
    requested_at TIMESTAMP(6) NOT NULL,
    decided_at TIMESTAMP(6) NULL,
    CONSTRAINT uq_student_group_approval_allocation UNIQUE (allocation_id),
    CONSTRAINT fk_student_group_approval_allocation FOREIGN KEY (allocation_id) REFERENCES student_group_allocation(allocation_id) ON DELETE CASCADE,
    CONSTRAINT fk_student_group_approval_student FOREIGN KEY (student_user_id) REFERENCES users(user_id) ON DELETE CASCADE,
    INDEX ix_student_group_approval_student (student_user_id, status)
);
