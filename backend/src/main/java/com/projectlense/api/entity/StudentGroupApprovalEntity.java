package com.projectlense.api.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "student_group_approvals")
public class StudentGroupApprovalEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "approval_id") private Long id;
    @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "allocation_id", nullable = false) private StudentGroupAllocationEntity allocation;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "student_user_id", nullable = false) private UserEntity student;
    @Column(nullable = false, length = 16) private String status;
    @Column(name = "requested_at", nullable = false) private Instant requestedAt;
    @Column(name = "decided_at") private Instant decidedAt;

    protected StudentGroupApprovalEntity() {}
    public StudentGroupApprovalEntity(StudentGroupAllocationEntity allocation, UserEntity student) {
        this.allocation = allocation; this.student = student; this.status = "PENDING"; this.requestedAt = Instant.now();
    }
    public Long getId() { return id; }
    public StudentGroupAllocationEntity getAllocation() { return allocation; }
    public UserEntity getStudent() { return student; }
    public String getStatus() { return status; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public void decide(String decision) { status = decision; decidedAt = Instant.now(); }
    public void reset() { status = "PENDING"; decidedAt = null; requestedAt = Instant.now(); }
}
