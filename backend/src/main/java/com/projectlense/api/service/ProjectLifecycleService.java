package com.projectlense.api.service;

import com.projectlense.api.dto.ProjectWorkflowDtos;
import com.projectlense.api.entity.ProjectEntity;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.repository.ProjectDataRepository;
import com.projectlense.api.repository.ProjectJsonRepository;
import com.projectlense.api.repository.UserRepository;
import com.projectlense.api.repository.StudentGroupAllocationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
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

    public ProjectLifecycleService(ProjectJsonRepository projects, ProjectDataRepository projectData, UserRepository users,
                                   StudentGroupAllocationRepository allocations, StudentGroupApprovalService groupApprovals) {
        this.projects = projects;
        this.projectData = projectData;
        this.users = users;
        this.allocations = allocations;
        this.groupApprovals = groupApprovals;
    }

    @Transactional
    public Map<String, Object> create(ProjectWorkflowDtos.ProjectCreateRequest request, UserEntity owner) {
        if (request == null || request.title() == null || request.title().isBlank() || request.title().trim().length() > 500
                || request.academicYear() == null || request.academicYear().isBlank() || request.academicYear().trim().length() > 50
                || request.facultyGuide() == null || request.facultyGuide().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project title, academic year, and assigned faculty guide are required");
        }
        if (request.description() != null && request.description().length() > 20000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project description is too long");
        }
        String title = request.title().trim();
        String submittedYear = request.academicYear().trim();
        String expandedYear = submittedYear.matches("[0-9]{4}-[0-9]{2}")
                ? submittedYear.substring(0, 5) + submittedYear.substring(0, 2) + submittedYear.substring(5) : submittedYear;
        var linkedAllocations = allocations.findByStudentUser_Id(owner.getId());
        for (var row : linkedAllocations) {
            String approvalStatus = groupApprovals.statusFor(row);
            if (approvalStatus != null && !"APPROVED".equals(approvalStatus))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your faculty guide must approve your group membership before you submit a project");
        }
        var assigned = linkedAllocations.stream().filter(row -> expandedYear.equals(row.getAcademicYear())).findFirst();
        String year = assigned.map(row -> row.getAcademicYear()).orElse(submittedYear);
        String normalized = ProjectJsonRepository.normalize(title);
        if (projectData.existsByNormalizedTitleAndAcademicYear(normalized, year)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A project with this title already exists for the academic year");
        }
        UserEntity faculty = findFaculty(request.facultyGuide());
        if (assigned.isPresent() && !assigned.get().getFacultyGuideName().equalsIgnoreCase(faculty.getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select the faculty guide assigned to your official group");
        }
        String id = "proj-" + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("id", id); record.put("title", title); record.put("description", blankToNull(request.description()));
        record.put("department", blankToNull(request.department())); record.put("academic_year", year);
        record.put("faculty_guide", faculty.getName()); record.put("faculty_id", faculty.getId());
        record.put("student_id", owner.getId()); record.put("student_name", owner.getName());
        assigned.ifPresent(row -> { record.put("group_number", String.valueOf(row.getGroupNumber()));
            record.put("division", row.getDivision()); record.put("roll_number", row.getRollNumber()); });
        record.put("status", "pending_reviews"); record.put("submitted_at", Instant.now().toString());
        return projects.insert(record);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> facultyGuides() {
        return users.findAllByRoleOrderByNameAsc("faculty").stream().map(user -> Map.<String, Object>of(
                "id", user.getId(), "name", user.getName(), "email", user.getEmail(),
                "department", user.getDepartment() == null ? "" : user.getDepartment())).toList();
    }

    private UserEntity findFaculty(String identity) {
        String value = identity.trim();
        UserEntity user = users.findByEmail(value.toLowerCase()).orElseGet(() -> users.findById(value)
                .or(() -> users.findFirstByNameIgnoreCaseAndRole(value, "faculty"))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Select a faculty guide account that has already been provisioned")));
        if (!"faculty".equalsIgnoreCase(user.getRole())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected guide must have a faculty account");
        }
        return user;
    }

    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
