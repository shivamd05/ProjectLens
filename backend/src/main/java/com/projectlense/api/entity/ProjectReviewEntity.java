package com.projectlense.api.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "project_reviews", uniqueConstraints =
        @UniqueConstraint(name = "uq_project_review_project_stage", columnNames = {"project_id", "review_id"}))
public class ProjectReviewEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotNull @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private ProjectEntity project;

    @NotNull @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false)
    private ProjectReviewStageEntity stage;

    @NotNull @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faculty_id", nullable = false)
    private UserEntity faculty;

    @NotNull @DecimalMin("0.00") @Digits(integer = 3, fraction = 2)
    @Column(name = "marks_obtained", nullable = false, precision = 5, scale = 2)
    private BigDecimal marksObtained;

    @Column(name = "student_marks_json", columnDefinition = "LONGTEXT")
    private String studentMarksJson;

    @Column(name = "evaluation_status", nullable = false, length = 16)
    private String evaluationStatus = "DRAFT";
    @Column(name = "synopsis_submitted") private Boolean synopsisSubmitted;
    @Column(name = "field_visit_done") private Boolean fieldVisitDone;
    @Column(name = "research_papers_reviewed") private Integer researchPapersReviewed;
    @Column(name = "academic_year", length = 50) private String academicYear;
    @Column(name = "semester", length = 20) private String semester;
    @Column(name = "submitted_at") private Instant submittedAt;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "updated_by") private UserEntity updatedBy;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    @NotNull
    @Column(name = "review_date", nullable = false)
    private LocalDate reviewDate;

    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @UpdateTimestamp @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ProjectReviewEntity() {}
    public Integer getId() { return id; }
    public ProjectEntity getProject() { return project; }
    public void setProject(ProjectEntity project) { this.project = project; }
    public ProjectReviewStageEntity getStage() { return stage; }
    public void setStage(ProjectReviewStageEntity stage) { this.stage = stage; }
    public UserEntity getFaculty() { return faculty; }
    public void setFaculty(UserEntity faculty) { this.faculty = faculty; }
    public BigDecimal getMarksObtained() { return marksObtained; }
    public void setMarksObtained(BigDecimal marksObtained) { this.marksObtained = marksObtained; }
    public String getStudentMarksJson() { return studentMarksJson; }
    public void setStudentMarksJson(String studentMarksJson) { this.studentMarksJson = studentMarksJson; }
    public String getEvaluationStatus() { return evaluationStatus; }
    public void setEvaluationStatus(String value) { evaluationStatus = value; }
    public Boolean getSynopsisSubmitted() { return synopsisSubmitted; }
    public void setSynopsisSubmitted(Boolean value) { synopsisSubmitted = value; }
    public Boolean getFieldVisitDone() { return fieldVisitDone; }
    public void setFieldVisitDone(Boolean value) { fieldVisitDone = value; }
    public Integer getResearchPapersReviewed() { return researchPapersReviewed; }
    public void setResearchPapersReviewed(Integer value) { researchPapersReviewed = value; }
    public String getAcademicYear() { return academicYear; }
    public void setAcademicYear(String value) { academicYear = value; }
    public String getSemester() { return semester; }
    public void setSemester(String value) { semester = value; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant value) { submittedAt = value; }
    public UserEntity getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UserEntity value) { updatedBy = value; }
    public String getFeedback() { return feedback; }
    public void setFeedback(String feedback) { this.feedback = feedback; }
    public LocalDate getReviewDate() { return reviewDate; }
    public void setReviewDate(LocalDate reviewDate) { this.reviewDate = reviewDate; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
