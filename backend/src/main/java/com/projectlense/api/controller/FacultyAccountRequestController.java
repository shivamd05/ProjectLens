package com.projectlense.api.controller;

import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.service.FacultyAccountRequestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;

@RestController
public class FacultyAccountRequestController {
    private final FacultyAccountRequestService requests;
    public FacultyAccountRequestController(FacultyAccountRequestService requests) { this.requests = requests; }
    public record RequestBody(@NotBlank @Size(max = 255) String name,
                              @NotBlank @Email @Size(max = 320) String email,
                              @NotBlank @Size(max = 255) String department,
                              @NotBlank @Size(min = 10, max = 128) String password) {}

    @PostMapping("/api/auth/faculty-requests") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> submit(@Valid @org.springframework.web.bind.annotation.RequestBody RequestBody body) {
        return requests.submit(body.name(), body.email(), body.department(), body.password());
    }
    @GetMapping("/api/admin/faculty-requests")
    public List<Map<String, Object>> list() { return requests.list(); }
    @PostMapping("/api/admin/faculty-requests/{id}/approve")
    public Map<String, Object> approve(@PathVariable String id, Authentication authentication) {
        return requests.decide(id, true, admin(authentication));
    }
    @PostMapping("/api/admin/faculty-requests/{id}/reject")
    public Map<String, Object> reject(@PathVariable String id, Authentication authentication) {
        return requests.decide(id, false, admin(authentication));
    }
    private static UserEntity admin(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserEntity user && "admin".equals(user.getRole())) return user;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator account required");
    }
}
