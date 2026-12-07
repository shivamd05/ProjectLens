package com.projectlense.api.service;

import com.projectlense.api.dto.AllocationDtos.AllocationRequest;
import com.projectlense.api.entity.StudentGroupAllocationEntity;
import com.projectlense.api.entity.UserEntity;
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
    public StudentGroupAllocationService(StudentGroupAllocationRepository allocations, UserRepository users, StudentGroupApprovalService approvals) {
        this.allocations = allocations; this.users = users; this.approvals = approvals;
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
        StudentGroupAllocationEntity entity = new StudentGroupAllocationEntity();
        apply(entity, request); entity = allocations.save(entity); approvals.ensureRequest(entity); return view(entity);
    }
    @Transactional
    public Map<String,Object> update(long id, AllocationRequest request) {
        StudentGroupAllocationEntity entity = find(id);
        apply(entity, request); entity = allocations.save(entity); approvals.ensureRequest(entity); return view(entity);
    }
    @Transactional
    public void delete(long id) { allocations.delete(find(id)); }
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
        for (AllocationRequest row : records) imported.add(create(row));
        return Map.of("imported", imported.size(), "records", imported);
    }
    @Transactional
    public List<Map<String,Object>> assignGuide(String year, String division, int group, String guideName, String guideId) {
        List<StudentGroupAllocationEntity> members = allocations.findByAcademicYearAndDivisionAndGroupNumber(year, division, group);
        if (members.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found");
        UserEntity guide = faculty(guideName, guideId);
        for (var member : members) {
            if (!Objects.equals(member.getFacultyGuide() == null ? null : member.getFacultyGuide().getId(), guide == null ? null : guide.getId()))
                approvals.resetForGuideChange(member);
            member.setFacultyGuideName(guideName.trim()); member.setFacultyGuide(guide);
        }
        List<StudentGroupAllocationEntity> saved = allocations.saveAll(members);
        saved.forEach(approvals::ensureRequest);
        return saved.stream().map(this::view).toList();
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
