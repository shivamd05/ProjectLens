package com.projectlense.api.service;

import com.projectlense.api.dto.ProjectWorkflowDtos;
import com.projectlense.api.entity.ProjectEntity;
import com.projectlense.api.entity.StudentGroupAllocationEntity;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.notification.NotificationService;
import com.projectlense.api.notification.NotificationType;
import com.projectlense.api.repository.ProjectDataRepository;
import com.projectlense.api.repository.ProjectJsonRepository;
import com.projectlense.api.repository.UserRepository;
import com.projectlense.api.repository.StudentGroupAllocationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ProjectLifecycleService {
    private final ProjectJsonRepository projects;
    private final ProjectDataRepository projectData;
    private final UserRepository users;
    private final StudentGroupAllocationRepository allocations;
    private final StudentGroupApprovalService groupApprovals;
    private final NotificationService notifications;

    public ProjectLifecycleService(ProjectJsonRepository projects, ProjectDataRepository projectData, UserRepository users,
                                   StudentGroupAllocationRepository allocations, StudentGroupApprovalService groupApprovals,
                                   NotificationService notifications) {
        this.projects = projects;
        this.projectData = projectData;
        this.users = users;
        this.allocations = allocations;
        this.groupApprovals = groupApprovals;
        this.notifications = notifications;
    }

    @Transactional
    public Map<String, Object> create(ProjectWorkflowDtos.ProjectCreateRequest request, UserEntity owner) {
        if (request == null || request.title() == null || request.title().isBlank() || request.title().trim().length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project title is required");
        }
        if (request.description() != null && request.description().length() > 20000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project description is too long");
        }
        String title = request.title().trim();
        var linkedAllocations = allocations.findByStudentUser_Id(owner.getId());
        if (linkedAllocations.isEmpty())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your student account must be linked to an official group allocation before submitting");
        var latest = linkedAllocations.stream().max(Comparator.comparing(StudentGroupAllocationEntity::getAcademicYear)).orElseThrow();
        if (linkedAllocations.stream().filter(row -> row.getAcademicYear().equals(latest.getAcademicYear())).count() != 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Multiple current group allocations are linked to your account. Ask an administrator to correct them.");
        for (var row : linkedAllocations) {
            String approvalStatus = groupApprovals.statusFor(row);
            if (!"APPROVED".equals(approvalStatus))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your faculty guide must approve your group membership before you submit a project");
        }
        String year = latest.getAcademicYear();
        UserEntity faculty = latest.getFacultyGuide();
        if (faculty == null || !"faculty".equalsIgnoreCase(faculty.getRole()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your official group has no linked faculty guide account. Contact an administrator.");
        String normalized = ProjectJsonRepository.normalize(title);
        if (projectData.existsByNormalizedTitleAndAcademicYear(normalized, year)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A project with this title already exists for the academic year");
        }
        String id = "proj-" + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("id", id); record.put("title", title); record.put("description", blankToNull(request.description()));
        record.put("department", latest.getBranch()); record.put("academic_year", year);
        record.put("faculty_guide", faculty.getName()); record.put("faculty_id", faculty.getId());
        record.put("student_id", owner.getId()); record.put("student_name", owner.getName());
        record.put("group_number", String.valueOf(latest.getGroupNumber()));
        record.put("division", latest.getDivision()); record.put("roll_number", latest.getRollNumber());
        record.put("status", "pending_reviews"); record.put("submitted_at", Instant.now().toString());
        Map<String, Object> saved = projects.insert(record);
        notifications.project(NotificationType.PROJECT_TITLE_SUBMITTED, id, owner.getId(), "Project title submitted",
                "Group " + latest.getGroupNumber() + " submitted the project title “" + title + "”.", true, true, false);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> facultyGuides() {
        return users.findAllByRoleOrderByNameAsc("faculty").stream().map(user -> Map.<String, Object>of(
                "id", user.getId(), "name", user.getName(), "email", user.getEmail(),
                "department", user.getDepartment() == null ? "" : user.getDepartment())).toList();
    }

    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
