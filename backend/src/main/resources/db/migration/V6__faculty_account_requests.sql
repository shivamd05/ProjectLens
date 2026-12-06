CREATE TABLE faculty_account_requests (
    request_id VARCHAR(36) NOT NULL PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(320) NOT NULL,
    department VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NULL,
    status VARCHAR(16) NOT NULL,
    requested_at TIMESTAMP(6) NOT NULL,
    decided_at TIMESTAMP(6) NULL,
    decided_by VARCHAR(36) NULL,
    INDEX idx_faculty_requests_email_status (email, status),
    INDEX idx_faculty_requests_status_requested (status, requested_at)
);
