package com.projectlense.api.service;

import com.projectlense.api.entity.*;
import com.projectlense.api.notification.NotificationService;
import com.projectlense.api.notification.NotificationType;
import com.projectlense.api.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Service
public class AiEvaluationPersistenceService {
    private final AiEvaluationRepository evaluations;
    private final ProjectDataRepository projects;
    private final ProjectSubmissionRepository submissions;
    private final EvaluationRubricRepository rubrics;
    private final RubricCriterionRepository criteria;
    private final UserRepository users;
    private final AiEvaluationScoreEditRepository scoreEdits;
    private final NotificationService notifications;

    public AiEvaluationPersistenceService(AiEvaluationRepository evaluations, ProjectDataRepository projects,
                                          ProjectSubmissionRepository submissions, EvaluationRubricRepository rubrics,
                                          RubricCriterionRepository criteria, UserRepository users,
                                          AiEvaluationScoreEditRepository scoreEdits, NotificationService notifications) {
        this.evaluations = evaluations;
        this.projects = projects;
        this.submissions = submissions;
        this.rubrics = rubrics;
        this.criteria = criteria;
        this.users = users;
        this.scoreEdits = scoreEdits;
        this.notifications = notifications;
    }

    @Transactional
    public Integer pendingId(String projectId, Integer submissionId, Integer rubricId) {
        Optional<AiEvaluationEntity> latest = evaluations.findFirstBySubmission_IdAndRubric_IdOrderByEvaluatedAtDesc(submissionId, rubricId);
        if (latest.isPresent() && latest.get().getStatus() == EvaluationStatus.PENDING) return latest.get().getId();
        AiEvaluationEntity entity = new AiEvaluationEntity();
        entity.setProject(projects.getReferenceById(projectId));
        entity.setSubmission(submissions.getReferenceById(submissionId));
        entity.setRubric(rubrics.getReferenceById(rubricId));
        entity.setStatus(EvaluationStatus.PENDING);
        entity.setTotalMarks(BigDecimal.ZERO);
        return evaluations.saveAndFlush(entity).getId();
    }

    @Transactional
    public Map<String, Object> complete(Integer evaluationId, Integer submissionId, BigDecimal total,
                                        BigDecimal reviewTotal,
                                        String overallFeedback, List<CriterionResult> results, String actorId) {
        AiEvaluationEntity evaluation = evaluations.findById(evaluationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "AI evaluation not found"));
        if (evaluation.getStatus() != EvaluationStatus.PENDING) return toMap(evaluation);
        for (CriterionResult result : results) {
            AiEvaluationDetailEntity detail = new AiEvaluationDetailEntity();
            detail.setCriterion(criteria.getReferenceById(result.criterionId()));
            detail.setAwardedMarks(result.awardedMarks());
            detail.setJustification(result.justification());
            detail.setImprovementSuggestions(result.improvementSuggestions());
            evaluation.addDetail(detail);
        }
        evaluation.setTotalMarks(total);
        evaluation.setGeneratedTotalMarks(total);
        evaluation.setReviewMarks(reviewTotal);
        evaluation.setReviewMaximumMarks(BigDecimal.valueOf(50));
        evaluation.setFinalMarks(total.add(reviewTotal).multiply(BigDecimal.valueOf(100))
                .divide(evaluation.getRubric().getTotalMarks().add(BigDecimal.valueOf(50)), 2, RoundingMode.HALF_UP));
        evaluation.setGeneratedFinalMarks(evaluation.getFinalMarks());
        evaluation.setOverallFeedback(overallFeedback);
        evaluation.setStatus(EvaluationStatus.COMPLETED);
        evaluation.getProject().setStatus("evaluated");
        ProjectSubmissionEntity submission = submissions.findById(submissionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project submission not found"));
        submission.setStatus(SubmissionStatus.COMPLETED);
        submissions.save(submission);
        notifications.project(NotificationType.AI_COMPLETED, evaluation.getProject().getId(), actorId,
                "AI evaluation ready for faculty approval",
                "The AI evaluation for “" + evaluation.getProject().getTitle() + "” is complete and awaits faculty approval.",
                true, true, true);
        return toMap(evaluations.saveAndFlush(evaluation));
    }

    @Transactional
    public void markSubmission(Integer submissionId, SubmissionStatus status, String actorId) {
        ProjectSubmissionEntity submission = submissions.findById(submissionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project submission not found"));
        if (submission.getStatus() == status) return;
        boolean retrying = submission.getStatus() == SubmissionStatus.FAILED;
        submission.setStatus(status);
        ProjectEntity project = submission.getProject();
        if (status == SubmissionStatus.PROCESSING) {
            notifications.project(NotificationType.AI_STARTED, project.getId(), actorId,
                    retrying ? "AI evaluation restarted" : "AI evaluation started",
                    "The AI engine is evaluating “" + project.getTitle() + "”.", true, true, false);
        } else if (status == SubmissionStatus.FAILED) {
            notifications.project(NotificationType.AI_FAILED, project.getId(), actorId, "AI evaluation failed",
                    "The evaluation for “" + project.getTitle() + "” could not be completed. The assigned guide can retry it.",
                    true, true, true);
        }
    }

    @Transactional
    public void invalidateForReviewChange(String projectId) {
        Optional<AiEvaluationEntity> latest = evaluations.findFirstByProject_IdOrderByEvaluatedAtDesc(projectId);
        if (latest.isEmpty()) return;
        AiEvaluationEntity previous = latest.get();
        if (previous.getStatus() != EvaluationStatus.COMPLETED && previous.getStatus() != EvaluationStatus.APPROVED) return;
        AiEvaluationEntity pending = new AiEvaluationEntity();
        pending.setProject(previous.getProject()); pending.setSubmission(previous.getSubmission());
        pending.setRubric(previous.getRubric()); pending.setStatus(EvaluationStatus.PENDING);
        pending.setTotalMarks(BigDecimal.ZERO);
        evaluations.saveAndFlush(pending);
        previous.getProject().setStatus("under_review");
    }

    @Transactional(readOnly = true)
    public Optional<Map<String, Object>> latestForProject(String projectId) {
        return evaluations.findFirstByProject_IdOrderByEvaluatedAtDesc(projectId).map(AiEvaluationPersistenceService::toMap);
    }

    @Transactional(readOnly = true)
    public Optional<Map<String, Object>> latestForSubmission(Integer submissionId, Integer rubricId) {
        return evaluations.findFirstBySubmission_IdAndRubric_IdOrderByEvaluatedAtDesc(submissionId, rubricId)
                .map(AiEvaluationPersistenceService::toMap);
    }

    @Transactional(readOnly = true)
    public Optional<Map<String, Object>> get(Integer evaluationId) {
        return evaluations.findById(evaluationId).map(AiEvaluationPersistenceService::toMap);
    }

    @Transactional
    public Map<String, Object> updateScores(Integer evaluationId, String facultyId,
            BigDecimal aiScore, BigDecimal finalScore, String reason) {
        AiEvaluationEntity evaluation = evaluations.findById(evaluationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "AI evaluation not found"));
        if (evaluation.getStatus() != EvaluationStatus.COMPLETED || evaluation.getFinalMarks() == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Scores can be edited only before faculty approval or rejection");
        Integer latestId = evaluations.findFirstByProject_IdOrderByEvaluatedAtDesc(evaluation.getProject().getId())
                .map(AiEvaluationEntity::getId).orElse(null);
        if (!evaluationId.equals(latestId))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only the latest AI recommendation can be edited");
        Integer latestSubmissionId = submissions.findFirstByProject_IdOrderBySubmissionDateDesc(evaluation.getProject().getId())
                .map(ProjectSubmissionEntity::getId).orElse(null);
        if (!evaluation.getSubmission().getId().equals(latestSubmissionId))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A newer submission must be evaluated first");
        validateScore(aiScore, evaluation.getRubric().getTotalMarks(), "AI score");
        validateScore(finalScore, BigDecimal.valueOf(100), "Final score");
        if (evaluation.getTotalMarks().compareTo(aiScore) == 0 && evaluation.getFinalMarks().compareTo(finalScore) == 0)
            return toMap(evaluation);
        if (reason == null || reason.isBlank() || reason.trim().length() > 1000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a reason of at most 1000 characters for changing scores");
        UserEntity faculty = users.findById(facultyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Faculty account not found"));
        AiEvaluationScoreEditEntity edit = new AiEvaluationScoreEditEntity();
        edit.setEvaluation(evaluation); edit.setOldAiMarks(evaluation.getTotalMarks()); edit.setNewAiMarks(aiScore);
        edit.setOldFinalMarks(evaluation.getFinalMarks()); edit.setNewFinalMarks(finalScore);
        edit.setReason(reason.trim()); edit.setUpdatedBy(faculty); edit.setUpdatedAt(Instant.now());
        evaluation.setTotalMarks(aiScore); evaluation.setFinalMarks(finalScore);
        evaluation.setScoreAdjustmentReason(reason.trim()); evaluation.setScoreAdjustedBy(faculty);
        evaluation.setScoreAdjustedAt(edit.getUpdatedAt());
        scoreEdits.save(edit);
        notifications.project(NotificationType.AI_SCORES_ADJUSTED, evaluation.getProject().getId(), facultyId,
                "AI evaluation scores adjusted", "Scores for “" + evaluation.getProject().getTitle()
                        + "” were adjusted before approval.", false, false, true);
        return toMap(evaluations.saveAndFlush(evaluation));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> scoreHistory(Integer evaluationId) {
        if (!evaluations.existsById(evaluationId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "AI evaluation not found");
        return scoreEdits.findByEvaluation_IdOrderByUpdatedAtDescIdDesc(evaluationId).stream().map(edit -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", edit.getId()); row.put("oldAiMarks", edit.getOldAiMarks());
            row.put("newAiMarks", edit.getNewAiMarks()); row.put("oldFinalMarks", edit.getOldFinalMarks());
            row.put("newFinalMarks", edit.getNewFinalMarks()); row.put("reason", edit.getReason());
            row.put("updatedBy", edit.getUpdatedBy().getName()); row.put("updatedAt", edit.getUpdatedAt());
            return row;
        }).toList();
    }

    private static void validateScore(BigDecimal value, BigDecimal maximum, String label) {
        if (value == null || value.signum() < 0 || value.compareTo(maximum) > 0
                || value.stripTrailingZeros().scale() > 2)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    label + " must be between 0 and " + maximum + " with at most two decimal places");
    }

    @Transactional
    public Map<String, Object> decide(Integer evaluationId, String userId, boolean approve, String feedback) {
        AiEvaluationEntity evaluation = evaluations.findById(evaluationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "AI evaluation not found"));
        if (evaluation.getStatus() != EvaluationStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a completed AI recommendation can be approved or rejected");
        }
        if (evaluation.getFinalMarks() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Complete the three official group review sheets and generate a new evaluation first");
        }
        Integer latestEvaluationId = evaluations.findFirstByProject_IdOrderByEvaluatedAtDesc(evaluation.getProject().getId())
                .map(AiEvaluationEntity::getId).orElse(null);
        if (!evaluation.getId().equals(latestEvaluationId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A newer group review or AI evaluation exists; generate and decide on the latest recommendation");
        }
        Integer latestSubmissionId = submissions.findFirstByProject_IdOrderBySubmissionDateDesc(evaluation.getProject().getId())
                .map(ProjectSubmissionEntity::getId).orElse(null);
        if (!evaluation.getSubmission().getId().equals(latestSubmissionId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A newer submission exists; evaluate it before making a decision");
        }
        boolean previouslyPublished = approve && evaluations.existsByProject_IdAndStatus(evaluation.getProject().getId(),
                EvaluationStatus.APPROVED);
        UserEntity user = users.getReferenceById(userId);
        evaluation.setStatus(approve ? EvaluationStatus.APPROVED : EvaluationStatus.REJECTED);
        evaluation.getProject().setStatus(approve ? "approved" : "under_review");
        evaluation.setDecisionBy(user); evaluation.setDecisionAt(Instant.now());
        evaluation.setDecisionFeedback(feedback == null || feedback.isBlank() ? null : feedback.trim());
        if (approve) {
            evaluation.setApprovedBy(user);
            evaluation.setApprovedAt(Instant.now());
            notifications.project(previouslyPublished ? NotificationType.FINAL_RESULT_UPDATED : NotificationType.FINAL_RESULT_PUBLISHED,
                    evaluation.getProject().getId(), userId,
                    previouslyPublished ? "Final project result updated" : "Final project result published",
                    "The faculty-approved evaluation report for “" + evaluation.getProject().getTitle() + "” is now available.",
                    true, true, true);
        } else {
            notifications.project(NotificationType.AI_REJECTED, evaluation.getProject().getId(), userId,
                    "AI recommendation rejected", "The recommendation for “" + evaluation.getProject().getTitle()
                            + "” was rejected and a new evaluation is required.", true, true, false);
        }
        return toMap(evaluations.saveAndFlush(evaluation));
    }

    private static Map<String, Object> toMap(AiEvaluationEntity evaluation) {
        List<Map<String, Object>> details = evaluation.getDetails().stream().map(detail -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("detailId", detail.getId()); row.put("criterionId", detail.getCriterion().getId());
            row.put("criterionName", detail.getCriterion().getName()); row.put("maximumMarks", detail.getCriterion().getMaxMarks());
            row.put("awardedMarks", detail.getAwardedMarks()); row.put("justification", detail.getJustification());
            row.put("improvementSuggestions", detail.getImprovementSuggestions());
            return row;
        }).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("evaluationId", evaluation.getId()); out.put("projectId", evaluation.getProject().getId());
        out.put("submissionId", evaluation.getSubmission().getId()); out.put("submissionType", evaluation.getSubmission().getSubmissionType());
        out.put("rubricId", evaluation.getRubric().getId()); out.put("rubricName", evaluation.getRubric().getName());
        out.put("totalMarks", evaluation.getTotalMarks()); out.put("maximumMarks", evaluation.getRubric().getTotalMarks());
        out.put("generatedTotalMarks", evaluation.getGeneratedTotalMarks());
        out.put("reviewMarks", evaluation.getReviewMarks()); out.put("reviewMaximumMarks", evaluation.getReviewMaximumMarks());
        out.put("finalMarks", evaluation.getFinalMarks()); out.put("finalMaximumMarks", 100);
        out.put("generatedFinalMarks", evaluation.getGeneratedFinalMarks());
        out.put("suggestedFinalMarks", evaluation.getReviewMarks() == null ? null
                : evaluation.getTotalMarks().add(evaluation.getReviewMarks()).multiply(BigDecimal.valueOf(100))
                .divide(evaluation.getRubric().getTotalMarks().add(BigDecimal.valueOf(50)), 2, RoundingMode.HALF_UP));
        out.put("scoreAdjustmentReason", evaluation.getScoreAdjustmentReason());
        out.put("scoreAdjustedBy", evaluation.getScoreAdjustedBy() == null ? null : evaluation.getScoreAdjustedBy().getName());
        out.put("scoreAdjustedAt", evaluation.getScoreAdjustedAt());
        out.put("overallFeedback", evaluation.getOverallFeedback()); out.put("status", evaluation.getStatus());
        out.put("evaluatedAt", evaluation.getEvaluatedAt());
        out.put("approvedBy", evaluation.getApprovedBy() == null ? null : Map.of("id", evaluation.getApprovedBy().getId(), "name", evaluation.getApprovedBy().getName()));
        out.put("approvedAt", evaluation.getApprovedAt());
        out.put("decisionBy", evaluation.getDecisionBy() == null ? null : Map.of("id", evaluation.getDecisionBy().getId(), "name", evaluation.getDecisionBy().getName()));
        out.put("decisionAt", evaluation.getDecisionAt()); out.put("decisionFeedback", evaluation.getDecisionFeedback());
        out.put("details", details);
        return out;
    }

    public record CriterionResult(Integer criterionId, BigDecimal awardedMarks, String justification, String improvementSuggestions) {}
}
