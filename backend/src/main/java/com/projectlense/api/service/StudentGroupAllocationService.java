package com.projectlense.api.service;

import com.projectlense.api.dto.AllocationDtos.AllocationRequest;
import com.projectlense.api.entity.StudentGroupAllocationEntity;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.notification.NotificationService;
import com.projectlense.api.notification.NotificationType;
import com.projectlense.api.repository.StudentGroupAllocationRepository;
import com.projectlense.api.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class StudentGroupAllocationService {
    private final StudentGroupAllocationRepository allocations;
    private final UserRepository users;
    private final StudentGroupApprovalService approvals;
    private final NotificationService notifications;
    public StudentGroupAllocationService(StudentGroupAllocationRepository allocations, UserRepository users,
            StudentGroupApprovalService approvals, NotificationService notifications) {
        this.allocations = allocations; this.users = users; this.approvals = approvals;
        this.notifications = notifications;
    }
    @Transactional(readOnly = true)
    public List<Map<String,Object>> list() { return allocations.findAll().stream().map(this::view).toList(); }
    @Transactional(readOnly = true)
    public Map<String,Object> get(long id) { return view(find(id)); }
    @Transactional(readOnly = true)
    public List<Map<String,Object>> myStudent(UserEntity user) {
        return allocations.findByStudentUser_Id(user.getId()).stream().map(this::view).toList();
    }
    @Transactional(readOnly = true)
    public List<Map<String,Object>> myFaculty(UserEntity user) {
        return allocations.findByFacultyGuide_IdOrderByAcademicYearDescDivisionAscGroupNumberAsc(user.getId()).stream().map(this::view).toList();
    }
    @Transactional(readOnly = true)
    public List<Map<String,Object>> group(String year, String division, int number) {
        return allocations.findByAcademicYearAndDivisionAndGroupNumber(year, division, number).stream().map(this::view).toList();
    }
    @Transactional
    public Map<String,Object> create(AllocationRequest request) {
        StudentGroupAllocationEntity entity = createAllocation(request);
        notifyAssignedStudent(entity, null);
        Group group = groupOf(entity);
        notifyRoster(group, "A student was added to " + group.label() + ".");
        notifications.admins(NotificationType.GROUP_MEMBERS_UPDATED, null, "Student allocation created",
                "An allocation was saved for " + group.label() + ".", "/allocations");
        if (entity.getFacultyGuide() == null) notifyUnlinkedGuide(group);
        return view(entity);
    }
    @Transactional
    public Map<String,Object> update(long id, AllocationRequest request) {
        StudentGroupAllocationEntity entity = find(id);
        Group previous = groupOf(entity);
        String previousGuide = userId(entity.getFacultyGuide());
        String previousStudent = userId(entity.getStudentUser());
        String previousName = entity.getStudentName();
        apply(entity, request);
        entity = allocations.save(entity);
        approvals.ensureRequest(entity);
        Group current = groupOf(entity);
        String currentStudent = userId(entity.getStudentUser());
        if (!previous.equals(current) || !Objects.equals(previousStudent, currentStudent)) {
            notifyAssignedStudent(entity, Objects.equals(previousStudent, currentStudent) ? previous : null);
            notifyRoster(previous, "A student moved out of " + previous.label() + " or changed their linked account.");
            if (!previous.equals(current)) notifyRoster(current, "A student joined " + current.label() + ".");
        } else if (!Objects.equals(previousName, entity.getStudentName())) {
            notifyRoster(current, "The member details for " + current.label() + " were updated.");
        }
        if (previous.equals(current) && !Objects.equals(previousGuide, userId(entity.getFacultyGuide()))) {
            notifyGuideChange(current, entity.getFacultyGuide(), previousGuide == null ? Set.of() : Set.of(previousGuide));
        }
        notifications.admins(NotificationType.GROUP_MEMBERS_UPDATED, null, "Student allocation updated",
                "An allocation was updated for " + current.label() + ".", "/allocations");
        if (entity.getFacultyGuide() == null) notifyUnlinkedGuide(current);
        return view(entity);
    }
    @Transactional
    public void delete(long id) {
        StudentGroupAllocationEntity entity = find(id);
        Group group = groupOf(entity);
        Set<String> formerRecipients = new HashSet<>();
        if (entity.getStudentUser() != null) formerRecipients.add(entity.getStudentUser().getId());
        if (entity.getFacultyGuide() != null) formerRecipients.add(entity.getFacultyGuide().getId());
        allocations.delete(entity);
        allocations.flush();
        notifications.users(NotificationType.GROUP_CHANGED, formerRecipients, null, "Project allocation removed",
                "A student allocation for " + group.label() + " was removed.", "/dashboard");
        notifyRoster(group, "A student allocation was removed from " + group.label() + ".");
        notifications.admins(NotificationType.GROUP_MEMBERS_UPDATED, null, "Student allocation removed",
                "An allocation was removed from " + group.label() + ".", "/allocations");
    }
    @Transactional
    public Map<String,Object> importRecords(List<AllocationRequest> records) {
        if (records.size() > 1000) throw bad("Import is limited to 1000 students");
        Set<String> rolls = new HashSet<>();
        Map<String,String> guides = new HashMap<>();
        for (AllocationRequest row : records) {
            validate(row);
            String rollKey = row.academicYear().trim() + "|" + row.rollNumber().trim().toUpperCase(Locale.ROOT);
            if (!rolls.add(rollKey)) throw bad("Duplicate roll number in preview: " + row.rollNumber());
            String groupKey = row.academicYear().trim() + "|" + row.division().trim().toUpperCase(Locale.ROOT) + "|" + row.groupNumber();
            String guide = row.facultyGuideName().trim();
            if (guides.putIfAbsent(groupKey, guide) != null && !guides.get(groupKey).equalsIgnoreCase(guide))
                throw bad("Conflicting faculty guides in group " + row.groupNumber());
        }
        List<Map<String,Object>> imported = new ArrayList<>();
        Set<Group> changedGroups = new LinkedHashSet<>();
        Set<Group> unlinkedGroups = new HashSet<>();
        for (AllocationRequest row : records) {
            StudentGroupAllocationEntity entity = createAllocation(row);
            Group group = groupOf(entity);
            changedGroups.add(group);
            if (entity.getFacultyGuide() == null) unlinkedGroups.add(group);
            notifyAssignedStudent(entity, null);
            imported.add(view(entity));
        }
        for (Group group : changedGroups) notifyRoster(group, "The official roster for " + group.label() + " was imported.");
        if (!imported.isEmpty()) {
            notifications.admins(NotificationType.IMPORT_COMPLETED, null, "Student allocations imported",
                    imported.size() + " student allocations across " + changedGroups.size() + " groups were imported.", "/allocations");
        }
        if (!unlinkedGroups.isEmpty()) {
            notifications.admins(NotificationType.IMPORT_ISSUES, null, "Imported groups need linked guides",
                    unlinkedGroups.size() + " imported groups need a faculty guide account linked.", "/allocations");
        }
        return Map.of("imported", imported.size(), "records", imported);
    }
    @Transactional
    public List<Map<String,Object>> assignGuide(String year, String division, int group, String guideName, String guideId) {
        List<StudentGroupAllocationEntity> members = allocations.findByAcademicYearAndDivisionAndGroupNumber(year, division, group);
        if (members.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found");
        UserEntity guide = faculty(guideName, guideId);
        Set<String> previousGuides = new HashSet<>();
        boolean changed = false;
        for (var member : members) {
            String previous = userId(member.getFacultyGuide());
            if (!Objects.equals(previous, userId(guide))) {
                approvals.resetForGuideChange(member);
                if (previous != null) previousGuides.add(previous);
                changed = true;
            }
            changed |= !Objects.equals(member.getFacultyGuideName(), guideName.trim());
            member.setFacultyGuideName(guideName.trim()); member.setFacultyGuide(guide);
        }
        List<StudentGroupAllocationEntity> saved = allocations.saveAll(members);
        saved.forEach(approvals::ensureRequest);
        if (changed) {
            Group updated = groupOf(saved.getFirst());
            notifyGuideChange(updated, guide, previousGuides);
            if (guide != null) {
                notifications.users(NotificationType.GROUP_APPROVAL_REQUESTED, List.of(guide.getId()), null,
                        "Review reassigned student approvals",
                        "Student memberships for " + updated.label() + " are ready for your review.", "/student-approvals");
            }
        }
        return saved.stream().map(this::view).toList();
    }

    private StudentGroupAllocationEntity createAllocation(AllocationRequest request) {
        StudentGroupAllocationEntity entity = new StudentGroupAllocationEntity();
        apply(entity, request);
        StudentGroupAllocationEntity saved = allocations.save(entity);
        approvals.ensureRequest(saved);
        return saved;
    }

    private void notifyAssignedStudent(StudentGroupAllocationEntity entity, Group previous) {
        if (entity.getStudentUser() == null) return;
        Group current = groupOf(entity);
        List<String> student = List.of(entity.getStudentUser().getId());
        notifications.users(previous == null ? NotificationType.GROUP_ASSIGNED : NotificationType.GROUP_CHANGED, student, null,
                previous == null ? "Project group assigned" : "Project group changed",
                "You have been assigned to " + current.label() + ".", "/dashboard");
        if (entity.getFacultyGuide() != null) {
            notifications.users(NotificationType.GUIDE_ASSIGNED, student, null,
                    "Project guide assigned", entity.getFacultyGuideName() + " is your project guide.", "/dashboard");
        }
    }

    private void notifyGuideChange(Group group, UserEntity guide, Set<String> previousGuides) {
        String message = guide == null
                ? "A faculty guide account needs to be linked to " + group.label() + "."
                : guide.getName() + " is now the assigned guide for " + group.label() + ".";
        notifications.group(NotificationType.GUIDE_CHANGED, group.year(), group.division(), group.number(), null,
                "Project guide changed", message, true, true);
        notifications.users(NotificationType.GUIDE_CHANGED, previousGuides, null, "Group guide reassigned",
                group.label() + " was reassigned to another guide.", "/dashboard");
        notifications.admins(NotificationType.GUIDE_CHANGED, null, "Group guide changed", message, "/allocations");
    }

    private void notifyUnlinkedGuide(Group group) {
        notifications.admins(NotificationType.IMPORT_ISSUES, null, "Group guide account missing",
                "Link a faculty guide account for " + group.label() + ".", "/allocations");
    }

    private void notifyRoster(Group group, String message) {
        notifications.group(NotificationType.GROUP_MEMBERS_UPDATED, group.year(), group.division(), group.number(), null,
                "Project group members updated", message, true, true);
    }

    private static String userId(UserEntity user) { return user == null ? null : user.getId(); }
    private static Group groupOf(StudentGroupAllocationEntity row) {
        return new Group(row.getAcademicYear(), row.getDivision(), row.getGroupNumber());
    }

    private record Group(String year, String division, int number) {
        String label() { return "Group " + number + " (" + division + ", " + year + ")"; }
    }
    private void apply(StudentGroupAllocationEntity entity, AllocationRequest row) {
        validate(row);
        String roll = row.rollNumber().trim().toUpperCase(Locale.ROOT);
        allocations.findByAcademicYearAndRollNumber(row.academicYear().trim(), roll).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), entity.getId())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Roll number already allocated for this academic year");
        });
        for (var existing : allocations.findByAcademicYearAndDivisionAndGroupNumber(row.academicYear().trim(), row.division().trim().toUpperCase(Locale.ROOT), row.groupNumber())) {
            if (!Objects.equals(existing.getId(), entity.getId()) && !existing.getFacultyGuideName().equalsIgnoreCase(row.facultyGuideName().trim()))
                throw bad("All students in a group must have the same guide. Use the group guide action to change it.");
        }
        UserEntity newStudent = user(row.studentUserId(), "student");
        if (entity.getId() != null && approvals.statusFor(entity) != null
                && !Objects.equals(entity.getStudentUser() == null ? null : entity.getStudentUser().getId(), newStudent == null ? null : newStudent.getId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This allocation has a student approval request; its student account cannot be changed");
        UserEntity newGuide = faculty(row.facultyGuideName(), row.facultyGuideId());
        if (entity.getId() != null && !Objects.equals(entity.getFacultyGuide() == null ? null : entity.getFacultyGuide().getId(), newGuide == null ? null : newGuide.getId()))
            approvals.resetForGuideChange(entity);
        entity.setRollNumber(roll); entity.setStudentName(row.studentName().trim());
        entity.setDivision(row.division().trim().toUpperCase(Locale.ROOT)); entity.setBranch(row.branch().trim());
        entity.setAcademicYear(row.academicYear().trim()); entity.setGroupNumber(row.groupNumber());
        entity.setFacultyGuideName(row.facultyGuideName().trim());
        entity.setFacultyGuide(newGuide);
        entity.setStudentUser(newStudent);
    }
    private void validate(AllocationRequest row) {
        if (row == null || row.rollNumber() == null || !row.rollNumber().trim().matches("(?i)BECO[0-9]{4}[A-Z][0-9]{3}")
                || row.academicYear() == null || !row.academicYear().trim().matches("[0-9]{4}-[0-9]{4}")
                || row.division() == null || !row.division().trim().matches("(?i)[A-Z]"))
            throw bad("Verify the full roll number, division and academic year before saving");
        String embeddedDivision = row.rollNumber().trim().substring(8,9);
        if (!embeddedDivision.equalsIgnoreCase(row.division().trim())) throw bad("Roll number and division do not match");
        if (row.groupNumber() == null || row.groupNumber() <= 0 || row.studentName() == null || row.studentName().isBlank()
                || row.branch() == null || row.branch().isBlank() || row.facultyGuideName() == null || row.facultyGuideName().isBlank())
            throw bad("Student, group, branch and guide are required");
    }
    private UserEntity faculty(String name, String id) {
        if (id != null && !id.isBlank()) {
            UserEntity user = user(id, "faculty");
            if (!user.getName().equalsIgnoreCase(name.trim())) throw bad("Faculty account name does not match the guide name");
            return user;
        }
        return users.findFirstByNameIgnoreCaseAndRole(name.trim(), "faculty").orElse(null);
    }
    private UserEntity user(String id, String role) {
        if (id == null || id.isBlank()) return null;
        UserEntity user = users.findById(id).orElseThrow(() -> bad("User account not found"));
        if (!role.equalsIgnoreCase(user.getRole())) throw bad("Account has the wrong role");
        return user;
    }
    private StudentGroupAllocationEntity find(long id) {
        return allocations.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Allocation not found"));
    }
    private Map<String,Object> view(StudentGroupAllocationEntity e) {
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("id", e.getId()); result.put("rollNumber", e.getRollNumber()); result.put("studentName", e.getStudentName());
        result.put("division", e.getDivision()); result.put("branch", e.getBranch()); result.put("academicYear", e.getAcademicYear());
        result.put("groupNumber", e.getGroupNumber()); result.put("facultyGuideName", e.getFacultyGuideName());
        result.put("facultyGuideId", e.getFacultyGuide() == null ? null : e.getFacultyGuide().getId());
        result.put("studentUserId", e.getStudentUser() == null ? null : e.getStudentUser().getId());
        result.put("approvalStatus", approvals.statusFor(e));
        return result;
    }
    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
}
