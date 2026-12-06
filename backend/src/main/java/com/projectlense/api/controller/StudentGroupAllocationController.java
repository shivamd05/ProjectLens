package com.projectlense.api.controller;

import com.projectlense.api.dto.AllocationDtos.AllocationRequest;
import com.projectlense.api.dto.AllocationDtos.ImportRequest;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.service.StudentGroupAllocationService;
import com.projectlense.api.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
public class StudentGroupAllocationController {
    private final StudentGroupAllocationService service;
    private final UserRepository users;
    public StudentGroupAllocationController(StudentGroupAllocationService service, UserRepository users) { this.service = service; this.users = users; }

    @GetMapping("/api/admin/student-allocations/accounts")
    public Map<String,Object> accounts() {
        return Map.of("students", users.findAllByRoleOrderByNameAsc("student").stream().map(u -> Map.of("id", u.getId(), "name", u.getName(), "email", u.getEmail())).toList(),
                "faculty", users.findAllByRoleOrderByNameAsc("faculty").stream().map(u -> Map.of("id", u.getId(), "name", u.getName(), "email", u.getEmail())).toList());
    }

    @GetMapping("/api/admin/student-allocations")
    public List<Map<String,Object>> list() { return service.list(); }
    @GetMapping("/api/admin/student-allocations/{id}")
    public Map<String,Object> get(@PathVariable long id) { return service.get(id); }
    @PostMapping("/api/admin/student-allocations") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> create(@Valid @RequestBody AllocationRequest request) { return service.create(request); }
    @PutMapping("/api/admin/student-allocations/{id}")
    public Map<String,Object> update(@PathVariable long id, @Valid @RequestBody AllocationRequest request) { return service.update(id, request); }
    @DeleteMapping("/api/admin/student-allocations/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) { service.delete(id); }
    @PostMapping("/api/admin/student-allocations/import")
    public Map<String,Object> importRecords(@Valid @RequestBody ImportRequest request) { return service.importRecords(request.records()); }
    @GetMapping("/api/admin/groups")
    public List<Map<String,Object>> groups() {
        Map<String,List<Map<String,Object>>> grouped = new LinkedHashMap<>();
        for (var row : service.list()) {
            String key = row.get("academicYear") + "|" + row.get("division") + "|" + row.get("groupNumber");
            grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(row);
        }
        return grouped.values().stream().map(rows -> {
            var first = rows.get(0);
            return Map.<String,Object>of("academicYear", first.get("academicYear"), "division", first.get("division"),
                    "groupNumber", first.get("groupNumber"), "facultyGuideName", first.get("facultyGuideName"),
                    "studentCount", rows.size());
        }).toList();
    }
    @GetMapping("/api/admin/groups/{groupNumber}/students")
    public List<Map<String,Object>> group(@PathVariable int groupNumber, @RequestParam String academicYear, @RequestParam String division) {
        return service.group(academicYear, division, groupNumber);
    }
    public record GuideRequest(String academicYear, String division, String facultyGuideName, String facultyGuideId) {}
    @PutMapping("/api/admin/groups/{groupNumber}/guide")
    public List<Map<String,Object>> guide(@PathVariable int groupNumber, @RequestBody GuideRequest request) {
        if (request.academicYear() == null || request.division() == null || request.facultyGuideName() == null || request.facultyGuideName().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year, division and guide are required");
        return service.assignGuide(request.academicYear(), request.division(), groupNumber, request.facultyGuideName(), request.facultyGuideId());
    }
    @GetMapping("/api/student/my-allocation")
    public List<Map<String,Object>> myStudent(Authentication auth) { return service.myStudent(user(auth)); }
    @GetMapping("/api/faculty/my-groups")
    public List<Map<String,Object>> myFaculty(Authentication auth) { return service.myFaculty(user(auth)); }
    private static UserEntity user(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof UserEntity user) return user;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
}
