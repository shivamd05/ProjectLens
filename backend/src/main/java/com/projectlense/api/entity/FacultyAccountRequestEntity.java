package com.projectlense.api.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "faculty_account_requests")
public class FacultyAccountRequestEntity {
    @Id @Column(name = "request_id", length = 36) private String id;
    @Column(name = "full_name", nullable = false, length = 255) private String name;
    @Column(nullable = false, length = 320) private String email;
    @Column(nullable = false, length = 255) private String department;
    @Column(name = "password_hash", length = 100) private String passwordHash;
    @Column(nullable = false, length = 16) private String status;
    @Column(name = "requested_at", nullable = false) private Instant requestedAt;
    @Column(name = "decided_at") private Instant decidedAt;
    @Column(name = "decided_by", length = 36) private String decidedBy;

    protected FacultyAccountRequestEntity() {}
    public FacultyAccountRequestEntity(String id, String name, String email, String department, String passwordHash) {
        this.id = id; this.name = name; this.email = email; this.department = department;
        this.passwordHash = passwordHash; this.status = "PENDING"; this.requestedAt = Instant.now();
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getDepartment() { return department; }
    public String getPasswordHash() { return passwordHash; }
    public String getStatus() { return status; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getDecidedBy() { return decidedBy; }
    public void decide(String decision, String adminId) {
        this.status = decision; this.decidedAt = Instant.now(); this.decidedBy = adminId;
        this.passwordHash = null;
    }
}
