package com.projectlense.api.controller;

import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.service.StudentGroupApprovalService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;

@RestController
public class StudentGroupApprovalController {
    private final StudentGroupApprovalService service;
    public StudentGroupApprovalController(StudentGroupApprovalService service) { this.service = service; }
    @GetMapping("/api/student/approval-status") public Map<String, Object> studentStatus(Authentication auth) { return service.studentStatus(user(auth)); }
    @GetMapping("/api/faculty/student-approvals") public List<Map<String, Object>> list(Authentication auth) { return service.forFaculty(user(auth)); }
    @PostMapping("/api/faculty/student-approvals/{id}/approve") public Map<String, Object> approve(@PathVariable long id, Authentication auth) { return service.decide(id, user(auth), "APPROVED"); }
    @PostMapping("/api/faculty/student-approvals/{id}/reject") public Map<String, Object> reject(@PathVariable long id, Authentication auth) { return service.decide(id, user(auth), "REJECTED"); }
    private static UserEntity user(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof UserEntity user) return user;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
}
