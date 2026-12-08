package com.projectlense.api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ai_evaluation_score_edits")
public class AiEvaluationScoreEditEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "evaluation_id", nullable = false)
    private AiEvaluationEntity evaluation;
    @Column(name = "old_ai_marks", nullable = false, precision = 5, scale = 2) private BigDecimal oldAiMarks;
    @Column(name = "new_ai_marks", nullable = false, precision = 5, scale = 2) private BigDecimal newAiMarks;
    @Column(name = "old_final_marks", nullable = false, precision = 6, scale = 2) private BigDecimal oldFinalMarks;
    @Column(name = "new_final_marks", nullable = false, precision = 6, scale = 2) private BigDecimal newFinalMarks;
    @Column(name = "update_reason", nullable = false, length = 1000) private String reason;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "updated_by", nullable = false)
    private UserEntity updatedBy;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    public Long getId() { return id; }
    public AiEvaluationEntity getEvaluation() { return evaluation; }
    public void setEvaluation(AiEvaluationEntity value) { evaluation = value; }
    public BigDecimal getOldAiMarks() { return oldAiMarks; }
    public void setOldAiMarks(BigDecimal value) { oldAiMarks = value; }
    public BigDecimal getNewAiMarks() { return newAiMarks; }
    public void setNewAiMarks(BigDecimal value) { newAiMarks = value; }
    public BigDecimal getOldFinalMarks() { return oldFinalMarks; }
    public void setOldFinalMarks(BigDecimal value) { oldFinalMarks = value; }
    public BigDecimal getNewFinalMarks() { return newFinalMarks; }
    public void setNewFinalMarks(BigDecimal value) { newFinalMarks = value; }
    public String getReason() { return reason; }
    public void setReason(String value) { reason = value; }
    public UserEntity getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UserEntity value) { updatedBy = value; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant value) { updatedAt = value; }
}
