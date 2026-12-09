package com.projectlense.api.service;

import com.projectlense.api.entity.StudentGroupAllocationEntity;
import com.projectlense.api.entity.StudentGroupApprovalEntity;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.notification.NotificationService;
import com.projectlense.api.notification.NotificationType;
import com.projectlense.api.repository.StudentGroupAllocationRepository;
import com.projectlense.api.repository.StudentGroupApprovalRepository;
import com.projectlense.api.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class StudentGroupApprovalService {
    private final StudentGroupAllocationRepository allocations;
    private final StudentGroupApprovalRepository approvals;
    private final UserRepository users;
    private final NotificationService notifications;

    public StudentGroupApprovalService(StudentGroupAllocationRepository allocations, StudentGroupApprovalRepository approvals,
            UserRepository users, NotificationService notifications) {
        this.allocations = allocations; this.approvals = approvals; this.users = users;
        this.notifications = notifications;
    }

    @Transactional
    public void requestForNewStudent(UserEntity student, String rollNumber, String academicYear) {
        if (rollNumber == null || !rollNumber.trim().matches("(?i)BECO[0-9]{4}[A-Z][0-9]{3}")
                || academicYear == null || !academicYear.trim().matches("[0-9]{4}-[0-9]{4}"))
            throw bad("Enter the roll number and academic year from your official group allocation");
        String roll = rollNumber.trim().toUpperCase(Locale.ROOT);
        StudentGroupAllocationEntity allocation = allocations.findByAcademicYearAndRollNumber(academicYear.trim(), roll)
                .orElseThrow(() -> bad("No group allocation was found for this roll number and academic year. Contact an administrator."));
        if (allocation.getStudentUser() != null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This group allocation is already linked to a student account");
        if (!linkGuide(allocation))
            throw bad("The assigned faculty guide account is unavailable or ambiguous. Ask an administrator to link the guide.");
        allocation.setStudentUser(student);
        allocations.save(allocation);
        approvals.save(new StudentGroupApprovalEntity(allocation, student));
        notifyPending(allocation);
        notifications.users(NotificationType.GROUP_ASSIGNED, List.of(student.getId()), null,
                "Project group assigned", "You have been assigned to Group " + allocation.getGroupNumber() + ".", "/dashboard");
        notifications.users(NotificationType.GUIDE_ASSIGNED, List.of(student.getId()), null,
                "Project guide assigned", allocation.getFacultyGuideName() + " has been assigned as your project guide.", "/dashboard");
    }

    @Transactional
    public void ensureRequest(StudentGroupAllocationEntity allocation) {
        if (allocation.getStudentUser() == null || approvals.findByAllocation_Id(allocation.getId()).isPresent()) return;
        if (!linkGuide(allocation)) return;
        allocations.save(allocation);
        approvals.save(new StudentGroupApprovalEntity(allocation, allocation.getStudentUser()));
        notifyPending(allocation);
    }

    @Bean
    ApplicationRunner reconcileStudentApprovals(StudentGroupApprovalService service) {
        return args -> service.reconcileExisting();
    }

    @Transactional
    public void reconcileExisting() {
        for (StudentGroupAllocationEntity allocation : allocations.findAll()) ensureRequest(allocation);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> studentStatus(UserEntity student) {
        List<StudentGroupAllocationEntity> linkedAllocations = allocations.findByStudentUser_Id(student.getId());
        List<StudentGroupApprovalEntity> matches = approvals.findByAllocation_StudentUser_Id(student.getId());
        if (linkedAllocations.isEmpty() || matches.size() != linkedAllocations.size()) return Map.of("status", "UNASSIGNED");
        StudentGroupApprovalEntity approval = matches.stream().filter(item -> "REJECTED".equals(item.getStatus())).findFirst()
                .orElseGet(() -> matches.stream().filter(item -> "PENDING".equals(item.getStatus())).findFirst().orElse(matches.get(0)));
        StudentGroupAllocationEntity row = approval.getAllocation();
        return Map.of("status", approval.getStatus(), "groupNumber", row.getGroupNumber(),
                "facultyGuideName", row.getFacultyGuideName(), "academicYear", row.getAcademicYear(),
                "division", row.getDivision(), "rollNumber", row.getRollNumber());
    }

    @Transactional(readOnly = true)
    public boolean canAccessPortal(UserEntity student) {
        return "APPROVED".equals(studentStatus(student).get("status"));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> forFaculty(UserEntity faculty) {
        return approvals.findByAllocation_FacultyGuide_IdOrderByRequestedAtDesc(faculty.getId()).stream().map(this::view).toList();
    }

    @Transactional
    public Map<String, Object> decide(long id, UserEntity faculty, String decision) {
        StudentGroupApprovalEntity approval = approvals.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student approval request not found"));
        StudentGroupAllocationEntity allocation = approval.getAllocation();
        if (allocation.getFacultyGuide() == null || !faculty.getId().equals(allocation.getFacultyGuide().getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This group is assigned to another faculty guide");
        if (!"PENDING".equals(approval.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This request has already been decided");
        approval.decide(decision);
        StudentGroupApprovalEntity saved = approvals.save(approval);
        boolean approved = "APPROVED".equals(decision);
        notifications.users(approved ? NotificationType.GROUP_MEMBERSHIP_APPROVED : NotificationType.GROUP_MEMBERSHIP_REJECTED,
                List.of(approval.getStudent().getId()), faculty.getId(),
                approved ? "Group membership approved" : "Group membership rejected",
                "Your request to join Group " + allocation.getGroupNumber() + " was "
                        + (approved ? "approved." : "rejected. Contact your assigned guide for help."),
                approved ? "/dashboard" : null);
        return view(saved);
    }

    @Transactional(readOnly = true)
    public String statusFor(StudentGroupAllocationEntity allocation) {
        return approvals.findByAllocation_Id(allocation.getId()).map(StudentGroupApprovalEntity::getStatus).orElse(null);
    }

    @Transactional
    public void resetForGuideChange(StudentGroupAllocationEntity allocation) {
        if (allocation.getId() != null) approvals.findByAllocation_Id(allocation.getId()).ifPresent(StudentGroupApprovalEntity::reset);
    }

    private void notifyPending(StudentGroupAllocationEntity allocation) {
        String guideId = allocation.getFacultyGuide().getId();
        notifications.users(NotificationType.GROUP_APPROVAL_REQUESTED, List.of(guideId), allocation.getStudentUser().getId(),
                "Group membership awaiting approval",
                "A student in Group " + allocation.getGroupNumber() + " is waiting for your approval.", "/student-approvals");
    }

    private Map<String, Object> view(StudentGroupApprovalEntity approval) {
        StudentGroupAllocationEntity row = approval.getAllocation();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", approval.getId()); result.put("status", approval.getStatus());
        result.put("studentName", approval.getStudent().getName()); result.put("studentEmail", approval.getStudent().getEmail());
        result.put("officialStudentName", row.getStudentName());
        result.put("nameMatchesAllocation", normalized(approval.getStudent().getName()).equals(normalized(row.getStudentName())));
        result.put("rollNumber", row.getRollNumber()); result.put("academicYear", row.getAcademicYear());
        result.put("division", row.getDivision()); result.put("groupNumber", row.getGroupNumber());
        result.put("facultyGuideName", row.getFacultyGuideName());
        result.put("requestedAt", approval.getRequestedAt()); result.put("decidedAt", approval.getDecidedAt());
        return result;
    }
    private boolean linkGuide(StudentGroupAllocationEntity allocation) {
        if (allocation.getFacultyGuide() != null) return true;
        List<UserEntity> matches = users.findAllByRoleOrderByNameAsc("faculty").stream()
                .filter(user -> normalized(user.getName()).equals(normalized(allocation.getFacultyGuideName()))).toList();
        if (matches.size() != 1) return false;
        allocation.setFacultyGuide(matches.get(0));
        return true;
    }
    private static String normalized(String value) { return value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT); }
    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
}
