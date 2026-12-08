package com.projectlense.api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "project_review_criteria")
public class ProjectReviewCriterionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "criterion_id") private Integer id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "review_id", nullable = false) private ProjectReviewStageEntity stage;
    @Column(name = "criterion_code", nullable = false, length = 60) private String code;
    @Column(name = "criterion_name", nullable = false) private String name;
    @Column(name = "max_marks", nullable = false, precision = 5, scale = 2) private BigDecimal maxMarks;
    @Column(name = "display_order", nullable = false) private int displayOrder;
    @Column(name = "created_at", insertable = false, updatable = false) private java.time.Instant createdAt;
    @Column(name = "updated_at", insertable = false, updatable = false) private java.time.Instant updatedAt;
    public Integer getId() { return id; }
    public ProjectReviewStageEntity getStage() { return stage; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public BigDecimal getMaxMarks() { return maxMarks; }
    public int getDisplayOrder() { return displayOrder; }
}
