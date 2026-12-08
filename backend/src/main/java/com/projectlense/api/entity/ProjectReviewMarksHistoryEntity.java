package com.projectlense.api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "project_review_marks_history")
public class ProjectReviewMarksHistoryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "project_review_id", nullable = false) private ProjectReviewEntity review;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "criterion_id") private ProjectReviewCriterionEntity criterion;
    @Column(name = "old_marks", precision = 5, scale = 2) private BigDecimal oldMarks;
    @Column(name = "new_marks", precision = 5, scale = 2) private BigDecimal newMarks;
    @Column(name = "old_total_marks", nullable = false, precision = 5, scale = 2) private BigDecimal oldTotal;
    @Column(name = "new_total_marks", nullable = false, precision = 5, scale = 2) private BigDecimal newTotal;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "updated_by", nullable = false) private UserEntity updatedBy;
    @Column(name = "update_reason", nullable = false, length = 1000) private String reason;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    public Long getId() { return id; }
    public ProjectReviewEntity getReview() { return review; }
    public void setReview(ProjectReviewEntity value) { review = value; }
    public ProjectReviewCriterionEntity getCriterion() { return criterion; }
    public void setCriterion(ProjectReviewCriterionEntity value) { criterion = value; }
    public BigDecimal getOldMarks() { return oldMarks; }
    public void setOldMarks(BigDecimal value) { oldMarks = value; }
    public BigDecimal getNewMarks() { return newMarks; }
    public void setNewMarks(BigDecimal value) { newMarks = value; }
    public BigDecimal getOldTotal() { return oldTotal; }
    public void setOldTotal(BigDecimal value) { oldTotal = value; }
    public BigDecimal getNewTotal() { return newTotal; }
    public void setNewTotal(BigDecimal value) { newTotal = value; }
    public UserEntity getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UserEntity value) { updatedBy = value; }
    public String getReason() { return reason; }
    public void setReason(String value) { reason = value; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant value) { updatedAt = value; }
}
