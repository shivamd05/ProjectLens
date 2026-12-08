package com.projectlense.api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "project_review_criterion_marks")
public class ProjectReviewCriterionMarkEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Integer id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "project_review_id", nullable = false) private ProjectReviewEntity review;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "criterion_id", nullable = false) private ProjectReviewCriterionEntity criterion;
    @Column(name = "faculty_awarded_marks", nullable = false, precision = 5, scale = 2) private BigDecimal awardedMarks;
    @Column(name = "faculty_remarks", columnDefinition = "TEXT") private String remarks;
    @Column(name = "created_at", insertable = false, updatable = false) private java.time.Instant createdAt;
    @Column(name = "updated_at", insertable = false, updatable = false) private java.time.Instant updatedAt;
    public Integer getId() { return id; }
    public ProjectReviewEntity getReview() { return review; }
    public void setReview(ProjectReviewEntity value) { review = value; }
    public ProjectReviewCriterionEntity getCriterion() { return criterion; }
    public void setCriterion(ProjectReviewCriterionEntity value) { criterion = value; }
    public BigDecimal getAwardedMarks() { return awardedMarks; }
    public void setAwardedMarks(BigDecimal value) { awardedMarks = value; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String value) { remarks = value; }
}
