package com.projectlense.api.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.projectlense.api.dto.ProjectWorkflowDtos;
import com.projectlense.api.entity.*;
import com.projectlense.api.notification.NotificationService;
import com.projectlense.api.notification.NotificationType;
import com.projectlense.api.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProjectReviewService {
    private final ProjectReviewRepository reviews;
    private final ProjectReviewStageRepository stages;
    private final ProjectReviewCriterionRepository criteria;
    private final ProjectReviewCriterionMarkRepository marks;
    private final ProjectReviewMarksHistoryRepository history;
    private final StudentGroupAllocationRepository allocations;
    private final ProjectAccessService access;
    private final UserRepository users;
    private final AiEvaluationPersistenceService evaluations;
    private final ObjectMapper mapper;
    private final NotificationService notifications;
    private final ProjectSubmissionRepository submissions;

    public ProjectReviewService(ProjectReviewRepository reviews, ProjectReviewStageRepository stages,
            ProjectReviewCriterionRepository criteria, ProjectReviewCriterionMarkRepository marks,
            ProjectReviewMarksHistoryRepository history, StudentGroupAllocationRepository allocations,
            ProjectAccessService access, UserRepository users, AiEvaluationPersistenceService evaluations,
            ObjectMapper mapper, NotificationService notifications, ProjectSubmissionRepository submissions) {
        this.reviews = reviews; this.stages = stages; this.criteria = criteria; this.marks = marks;
        this.history = history; this.allocations = allocations; this.access = access;
        this.users = users; this.evaluations = evaluations; this.mapper = mapper;
        this.notifications = notifications; this.submissions = submissions;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(String projectId, UserEntity user) {
        ProjectEntity project = access.requireView(projectId, user);
        Map<Integer, ProjectReviewEntity> existing = reviews.findByProject_Id(projectId).stream()
                .collect(Collectors.toMap(review -> review.getStage().getId(), review -> review));
        List<Map<String, Object>> members = roster(project);
        return activeStages().stream().map(stage -> view(project, stage, existing.get(stage.getId()), members, user)).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> summary(String projectId, UserEntity user) {
        List<Map<String, Object>> rows = list(projectId, user);
        BigDecimal total = BigDecimal.ZERO;
        boolean complete = !rows.isEmpty();
        for (Map<String, Object> row : rows) {
            if (!Boolean.TRUE.equals(row.get("completed"))) complete = false;
            else total = total.add((BigDecimal) row.get("marksObtained"));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("projectId", projectId); out.put("reviews", rows);
        out.put("marksObtained", complete ? total : null);
        out.put("maximumMarks", 50); out.put("completed", complete);
        out.put("percentage", complete ? total.multiply(BigDecimal.valueOf(2)) : null);
        return out;
    }

    @Transactional
    public Map<String, Object> create(String projectId, ProjectWorkflowDtos.ReviewMarkRequest request, UserEntity user) {
        ProjectEntity project = access.requireFacultyGuideOrAdmin(projectId, user);
        ProjectReviewStageEntity stage = requireStage(request.reviewId());
        if (reviews.existsByProject_IdAndStage_Id(projectId, stage.getId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A review already exists for this project and stage; update it instead");
        requireRoster(project);
        ValidatedInput input = validate(stage, request);
        ProjectReviewEntity review = new ProjectReviewEntity();
        review.setProject(project); review.setStage(stage); review.setFaculty(currentUser(user));
        review.setReviewDate(request.reviewDate() == null ? LocalDate.now() : request.reviewDate());
        applyFields(review, project, request, input, user);
        try {
            reviews.saveAndFlush(review);
            saveMarks(review, input, Map.of());
            notifyReviewChange(project, review, null, null, false, null, user);
            return view(project, stage, review, roster(project), user);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A review already exists for this project and stage");
        }
    }

    @Transactional
    public Map<String, Object> update(String projectId, Integer recordId,
            ProjectWorkflowDtos.ReviewMarkRequest request, UserEntity user) {
        ProjectEntity project = access.requireFacultyGuideOrAdmin(projectId, user);
        ProjectReviewEntity review = requireReview(projectId, recordId);
        if (!ProjectAccessService.isAdmin(user) && !review.getFaculty().getId().equals(user.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the faculty member who entered this review or an administrator can modify it");
        if (!review.getStage().getId().equals(request.reviewId()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A review cannot be moved to another stage");
        requireRoster(project);
        ValidatedInput input = validate(review.getStage(), request);
        Map<Integer, ProjectReviewCriterionMarkEntity> old = marks.findByReview_Id(recordId).stream()
                .collect(Collectors.toMap(mark -> mark.getCriterion().getId(), mark -> mark));
        Map<Integer, BigDecimal> oldValues = old.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().getAwardedMarks()));
        boolean changed = old.size() != input.entries().size();
        for (var entry : input.entries().entrySet()) {
            ProjectReviewCriterionMarkEntity previous = old.get(entry.getKey());
            if (previous == null || previous.getAwardedMarks().compareTo(entry.getValue().awardedMarks()) != 0
                    || !Objects.equals(previous.getRemarks(), trimToNull(entry.getValue().remarks()))) changed = true;
        }
        if (changed && (request.updateReason() == null || request.updateReason().isBlank()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a reason for updating marks");
        BigDecimal oldTotal = review.getMarksObtained();
        String oldStatus = review.getEvaluationStatus();
        String oldFeedback = review.getFeedback();
        applyFields(review, project, request, input, user);
        if (request.reviewDate() != null) review.setReviewDate(request.reviewDate());
        reviews.saveAndFlush(review);
        saveMarks(review, input, old);
        if (changed) {
            for (var entry : input.entries().entrySet()) {
                ProjectReviewCriterionMarkEntity previous = old.get(entry.getKey());
                BigDecimal previousMark = oldValues.get(entry.getKey());
                BigDecimal nextMark = entry.getValue().awardedMarks();
                if (previousMark != null && previousMark.compareTo(nextMark) == 0) continue;
                recordHistory(review, criteria.getReferenceById(entry.getKey()), previousMark, nextMark,
                        oldTotal, input.total(), user, request.updateReason());
            }
            for (var entry : old.entrySet()) if (!input.entries().containsKey(entry.getKey()))
                recordHistory(review, entry.getValue().getCriterion(), oldValues.get(entry.getKey()), null,
                        oldTotal, input.total(), user, request.updateReason());
        }
        if (changed || !Objects.equals(oldStatus, input.status())) evaluations.invalidateForReviewChange(projectId);
        notifyReviewChange(project, review, oldStatus, oldTotal, changed, oldFeedback, user);
        return view(project, review.getStage(), review, roster(project), user);
    }

    private void notifyReviewChange(ProjectEntity project, ProjectReviewEntity review, String oldStatus,
            BigDecimal oldTotal, boolean marksChanged, String oldFeedback, UserEntity actor) {
        String reviewName = review.getStage().getName();
        String group = "Group " + project.getGroupNumber();
        if (!"COMPLETED".equals(review.getEvaluationStatus())) {
            notifications.project(NotificationType.REVIEW_DRAFT_SAVED, project.getId(), actor.getId(),
                    "Review draft saved", reviewName + " was saved as a draft for " + group + ".", false, true, false);
            return;
        }
        BigDecimal maximum = review.getStage().getMaxMarks();
        String actualScore = score(review.getMarksObtained(), maximum);
        if (!"COMPLETED".equals(oldStatus)) {
            notifications.project(NotificationType.REVIEW_MARKS_PUBLISHED, project.getId(), actor.getId(),
                    reviewName + " marks published", group + " received " + actualScore + " in " + reviewName + ".",
                    true, true, false);
            if (requiredStagesComplete(project.getId())) {
                notifications.project(NotificationType.ALL_REVIEWS_COMPLETED, project.getId(), actor.getId(),
                        "All project reviews completed", group + " has completed all required project reviews.",
                        true, true, false);
                if (submissions.existsByProject_Id(project.getId())) {
                    notifications.project(NotificationType.AI_ELIGIBLE, project.getId(), actor.getId(),
                            "Ready for AI evaluation", group + " has completed the required reviews and uploaded a final submission.",
                            true, true, false);
                }
            }
        } else if (marksChanged) {
            String change = oldTotal.compareTo(review.getMarksObtained()) == 0
                    ? " The total is " + actualScore + "."
                    : " The total changed from " + score(oldTotal, maximum) + " to " + actualScore + ".";
            notifications.project(NotificationType.REVIEW_MARKS_UPDATED, project.getId(), actor.getId(),
                    reviewName + " marks updated", group + "’s " + reviewName + " marks were updated." + change,
                    true, true, true);
        }
        if (review.getFeedback() != null && !Objects.equals(oldFeedback, review.getFeedback())) {
            notifications.project(NotificationType.REVIEW_FEEDBACK, project.getId(), actor.getId(),
                    "New review feedback", reviewName + " feedback is available for " + group + ".", true, false, false);
        }
    }

    private static String score(BigDecimal awarded, BigDecimal maximum) {
        return awarded.stripTrailingZeros().toPlainString() + "/" + maximum.stripTrailingZeros().toPlainString();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> history(String projectId, Integer recordId, UserEntity user) {
        access.requireFacultyGuideOrAdmin(projectId, user);
        requireReview(projectId, recordId);
        return history.findByReview_IdOrderByUpdatedAtDescIdDesc(recordId).stream().map(row -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", row.getId()); out.put("criterion", row.getCriterion() == null ? null : row.getCriterion().getName());
            out.put("oldMarks", row.getOldMarks()); out.put("newMarks", row.getNewMarks());
            out.put("oldTotal", row.getOldTotal()); out.put("newTotal", row.getNewTotal());
            out.put("updatedBy", row.getUpdatedBy().getName()); out.put("reason", row.getReason());
            out.put("updatedAt", row.getUpdatedAt()); return out;
        }).toList();
    }

    @Transactional(readOnly = true)
    public boolean requiredStagesComplete(String projectId) {
        List<ProjectReviewStageEntity> active = activeStages();
        if (active.size() != 3) return false;
        Map<Integer, ProjectReviewEntity> recorded = reviews.findByProject_Id(projectId).stream()
                .collect(Collectors.toMap(review -> review.getStage().getId(), review -> review));
        for (ProjectReviewStageEntity stage : active) {
            ProjectReviewEntity review = recorded.get(stage.getId());
            if (review == null || !"COMPLETED".equals(review.getEvaluationStatus())
                    || marks.findByReview_Id(review.getId()).size() != criteria.findByStage_IdOrderByDisplayOrderAsc(stage.getId()).size())
                return false;
        }
        return true;
    }

    @Transactional(readOnly = true)
    public BigDecimal totalGroupMarks(String projectId) {
        if (!requiredStagesComplete(projectId))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "All three group review evaluations must be completed");
        return reviews.findByProject_Id(projectId).stream()
                .filter(review -> review.getStage().isActive() && "COMPLETED".equals(review.getEvaluationStatus()))
                .map(ProjectReviewEntity::getMarksObtained).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> promptEvidence(String projectId) {
        List<Map<String, Object>> output = new ArrayList<>();
        for (ProjectReviewEntity review : reviews.findByProject_Id(projectId)) {
            if (!review.getStage().isActive() || !"COMPLETED".equals(review.getEvaluationStatus())) continue;
            Map<Integer, ProjectReviewCriterionMarkEntity> awarded = marks.findByReview_Id(review.getId()).stream()
                    .collect(Collectors.toMap(mark -> mark.getCriterion().getId(), mark -> mark));
            List<Map<String, Object>> criterionRows = new ArrayList<>();
            for (ProjectReviewCriterionEntity criterion : criteria.findByStage_IdOrderByDisplayOrderAsc(review.getStage().getId())) {
                ProjectReviewCriterionMarkEntity mark = awarded.get(criterion.getId());
                if (mark != null) criterionRows.add(Map.of("criterion", criterion.getName(),
                        "awardedMarks", mark.getAwardedMarks(), "maximumMarks", criterion.getMaxMarks()));
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("review", review.getStage().getName()); row.put("marks", review.getMarksObtained());
            row.put("maximumMarks", review.getStage().getMaxMarks()); row.put("criteria", criterionRows);
            if (review.getFeedback() != null) row.put("facultyFeedback", review.getFeedback().substring(0, Math.min(1000, review.getFeedback().length())));
            output.add(row);
        }
        output.sort(Comparator.comparing(row -> String.valueOf(row.get("review"))));
        return output;
    }

    private Map<String, Object> view(ProjectEntity project, ProjectReviewStageEntity stage,
            ProjectReviewEntity review, List<Map<String, Object>> members, UserEntity user) {
        boolean student = ProjectAccessService.isStudent(user);
        boolean visible = review != null && (!student || "COMPLETED".equals(review.getEvaluationStatus()));
        List<ProjectReviewCriterionEntity> rubric = criteria.findByStage_IdOrderByDisplayOrderAsc(stage.getId());
        Map<Integer, ProjectReviewCriterionMarkEntity> entered = !visible ? Map.of() : marks.findByReview_Id(review.getId()).stream()
                .collect(Collectors.toMap(mark -> mark.getCriterion().getId(), mark -> mark));
        List<Map<String, Object>> criterionRows = new ArrayList<>();
        for (ProjectReviewCriterionEntity criterion : rubric) {
            ProjectReviewCriterionMarkEntity mark = entered.get(criterion.getId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("criterionId", criterion.getId()); row.put("key", criterion.getCode());
            row.put("label", criterion.getName()); row.put("maximumMarks", criterion.getMaxMarks());
            row.put("awardedMarks", mark == null ? null : mark.getAwardedMarks());
            row.put("remarks", mark == null ? null : mark.getRemarks());
            criterionRows.add(row);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", stage.getId()); out.put("name", stage.getName()); out.put("maxMarks", stage.getMaxMarks());
        out.put("recordId", visible ? review.getId() : null);
        out.put("status", visible ? review.getEvaluationStatus() : "PENDING");
        out.put("completed", visible && "COMPLETED".equals(review.getEvaluationStatus()));
        out.put("marksObtained", visible ? review.getMarksObtained() : null);
        out.put("feedback", visible ? review.getFeedback() : null);
        out.put("reviewDate", visible ? review.getReviewDate() : null);
        out.put("facultyId", visible ? review.getFaculty().getId() : null);
        out.put("facultyName", visible ? review.getFaculty().getName() : null);
        out.put("updatedAt", visible ? review.getUpdatedAt() : null);
        out.put("updatedBy", visible && review.getUpdatedBy() != null ? review.getUpdatedBy().getName() : null);
        out.put("submittedAt", visible ? review.getSubmittedAt() : null);
        out.put("criteria", criterionRows);
        out.put("synopsisSubmitted", visible ? review.getSynopsisSubmitted() : null);
        out.put("fieldVisitDone", visible ? review.getFieldVisitDone() : null);
        out.put("researchPapersReviewed", visible ? review.getResearchPapersReviewed() : null);
        out.put("semester", visible && review.getSemester() != null ? review.getSemester() : "I");
        out.put("groupNumber", project.getGroupNumber()); out.put("division", division(project));
        out.put("projectTitle", project.getTitle()); out.put("academicYear", project.getAcademicYear());
        out.put("guideName", project.getFacultyCoordinator()); out.put("groupMembers", members);
        return out;
    }

    private ValidatedInput validate(ProjectReviewStageEntity stage, ProjectWorkflowDtos.ReviewMarkRequest request) {
        String status = request.status() == null ? "COMPLETED" : request.status().trim().toUpperCase(Locale.ROOT);
        if (!status.equals("DRAFT") && !status.equals("COMPLETED"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review status must be DRAFT or COMPLETED");
        List<ProjectReviewCriterionEntity> rubric = criteria.findByStage_IdOrderByDisplayOrderAsc(stage.getId());
        if (rubric.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Review rubric has no criteria");
        Map<Integer, ProjectReviewCriterionEntity> allowed = rubric.stream()
                .collect(Collectors.toMap(ProjectReviewCriterionEntity::getId, criterion -> criterion));
        Map<Integer, ProjectWorkflowDtos.CriterionMarkRequest> entries = new LinkedHashMap<>();
        for (var submitted : request.criterionMarks() == null ? List.<ProjectWorkflowDtos.CriterionMarkRequest>of() : request.criterionMarks()) {
            if (submitted == null || submitted.criterionId() == null || !allowed.containsKey(submitted.criterionId())
                    || entries.putIfAbsent(submitted.criterionId(), submitted) != null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown or duplicate review criterion");
            if (submitted.awardedMarks() == null) {
                if (status.equals("COMPLETED")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter every criterion mark before submitting");
                entries.remove(submitted.criterionId());
                continue;
            }
            BigDecimal maximum = allowed.get(submitted.criterionId()).getMaxMarks();
            BigDecimal awarded = submitted.awardedMarks();
            if (awarded.signum() < 0 || awarded.compareTo(maximum) > 0 || awarded.stripTrailingZeros().scale() > 2)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Marks for " + allowed.get(submitted.criterionId()).getName() + " must be between 0 and " + maximum);
        }
        if (status.equals("COMPLETED") && entries.size() != rubric.size())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter every criterion mark before submitting");
        BigDecimal total = entries.values().stream().map(ProjectWorkflowDtos.CriterionMarkRequest::awardedMarks)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(stage.getMaxMarks()) > 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review total exceeds " + stage.getMaxMarks());
        if (status.equals("COMPLETED") && stage.getName().equals("Project Review 1") && request.synopsisSubmitted() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select whether the synopsis was submitted");
        if (stage.getName().equals("Project Review 2")) {
            if (status.equals("COMPLETED") && request.fieldVisitDone() == null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select whether the field visit was done");
            if (request.researchPapersReviewed() != null && request.researchPapersReviewed() < 0)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Number of papers cannot be negative");
        }
        return new ValidatedInput(status, entries, total);
    }

    private void applyFields(ProjectReviewEntity review, ProjectEntity project,
            ProjectWorkflowDtos.ReviewMarkRequest request, ValidatedInput input, UserEntity user) {
        review.setMarksObtained(input.total()); review.setEvaluationStatus(input.status());
        review.setFeedback(trimToNull(request.feedback())); review.setSynopsisSubmitted(request.synopsisSubmitted());
        review.setFieldVisitDone(request.fieldVisitDone()); review.setResearchPapersReviewed(request.researchPapersReviewed());
        review.setAcademicYear(project.getAcademicYear());
        review.setSemester(request.semester() == null || request.semester().isBlank() ? "I" : request.semester().trim());
        review.setUpdatedBy(currentUser(user));
        if (input.status().equals("COMPLETED") && review.getSubmittedAt() == null) review.setSubmittedAt(Instant.now());
    }

    private void saveMarks(ProjectReviewEntity review, ValidatedInput input,
            Map<Integer, ProjectReviewCriterionMarkEntity> previous) {
        for (var entry : input.entries().entrySet()) {
            ProjectReviewCriterionMarkEntity mark = previous.get(entry.getKey());
            if (mark == null) {
                mark = new ProjectReviewCriterionMarkEntity();
                mark.setReview(review); mark.setCriterion(criteria.getReferenceById(entry.getKey()));
            }
            mark.setAwardedMarks(entry.getValue().awardedMarks());
            mark.setRemarks(trimToNull(entry.getValue().remarks()));
            marks.save(mark);
        }
        for (var entry : previous.entrySet()) if (!input.entries().containsKey(entry.getKey())) marks.delete(entry.getValue());
        marks.flush();
    }

    private void recordHistory(ProjectReviewEntity review, ProjectReviewCriterionEntity criterion,
            BigDecimal oldMark, BigDecimal newMark, BigDecimal oldTotal, BigDecimal newTotal,
            UserEntity user, String reason) {
        ProjectReviewMarksHistoryEntity item = new ProjectReviewMarksHistoryEntity();
        item.setReview(review); item.setCriterion(criterion); item.setOldMarks(oldMark); item.setNewMarks(newMark);
        item.setOldTotal(oldTotal); item.setNewTotal(newTotal); item.setUpdatedBy(currentUser(user));
        item.setReason(reason.trim()); item.setUpdatedAt(Instant.now()); history.save(item);
    }

    private List<ProjectReviewStageEntity> activeStages() {
        return stages.findAllByOrderByIdAsc().stream().filter(ProjectReviewStageEntity::isActive).toList();
    }
    private ProjectReviewStageEntity requireStage(Integer id) {
        ProjectReviewStageEntity stage = stages.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown review stage"));
        if (!stage.isActive()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review stage is no longer active");
        return stage;
    }
    private ProjectReviewEntity requireReview(String projectId, Integer id) {
        return reviews.findByIdAndProject_Id(id, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project review not found"));
    }
    private UserEntity currentUser(UserEntity user) {
        return users.findById(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current account no longer exists"));
    }
    private List<Map<String, Object>> requireRoster(ProjectEntity project) {
        List<Map<String, Object>> members = roster(project);
        if (members.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This project has no official group allocation roster");
        return members;
    }
    private List<Map<String, Object>> roster(ProjectEntity project) {
        String division = division(project);
        String facultyId = facultyId(project);
        int group;
        try { group = Integer.parseInt(project.getGroupNumber()); }
        catch (Exception e) { return List.of(); }
        if (division.isBlank()) return List.of();
        return allocations.findByAcademicYearAndDivisionAndGroupNumber(project.getAcademicYear(), division, group)
                .stream().filter(row -> facultyId.isBlank() || row.getFacultyGuide() != null
                        && facultyId.equals(row.getFacultyGuide().getId()))
                .sorted(Comparator.comparing(StudentGroupAllocationEntity::getRollNumber))
                .map(row -> Map.<String, Object>of("rollNumber", row.getRollNumber(),
                        "studentName", row.getStudentName(), "division", row.getDivision(),
                        "groupNumber", row.getGroupNumber())).toList();
    }
    private String division(ProjectEntity project) {
        try { return mapper.readTree(project.getApiPayloadJson() == null ? "{}" : project.getApiPayloadJson())
                .path("division").asText(""); }
        catch (Exception e) { return ""; }
    }
    private String facultyId(ProjectEntity project) {
        try { return mapper.readTree(project.getApiPayloadJson() == null ? "{}" : project.getApiPayloadJson())
                .path("faculty_id").asText(""); }
        catch (Exception e) { return ""; }
    }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private record ValidatedInput(String status, Map<Integer, ProjectWorkflowDtos.CriterionMarkRequest> entries,
                                  BigDecimal total) {}
}
