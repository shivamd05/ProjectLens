package com.projectlense.api.service;

import com.projectlense.api.entity.FacultyAccountRequestEntity;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.notification.NotificationService;
import com.projectlense.api.notification.NotificationType;
import com.projectlense.api.repository.FacultyAccountRequestRepository;
import com.projectlense.api.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class FacultyAccountRequestService {
    private final FacultyAccountRequestRepository requests;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final NotificationService notifications;
    public FacultyAccountRequestService(FacultyAccountRequestRepository requests, UserRepository users,
            PasswordEncoder passwords, NotificationService notifications) {
        this.requests = requests; this.users = users; this.passwords = passwords;
        this.notifications = notifications;
    }

    @Transactional
    public Map<String, Object> submit(String name, String email, String department, String password) {
        String normalized = email.trim().toLowerCase();
        if (users.findByEmail(normalized).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        if (requests.existsByEmailAndStatus(normalized, "PENDING")) throw new ResponseStatusException(HttpStatus.CONFLICT, "A faculty request for this email is already awaiting approval");
        FacultyAccountRequestEntity request = requests.save(new FacultyAccountRequestEntity(
                UUID.randomUUID().toString(), name.trim(), normalized, department.trim(), passwords.encode(password)));
        notifications.admins(NotificationType.FACULTY_REQUESTED, null, "Faculty account awaiting approval",
                request.getName() + " requested a faculty account.", "/faculty-requests");
        return view(request);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        return requests.findAllByOrderByRequestedAtDesc().stream().map(FacultyAccountRequestService::view).toList();
    }

    @Transactional
    public Map<String, Object> decide(String id, boolean approve, UserEntity administrator) {
        FacultyAccountRequestEntity request = requests.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Faculty request not found"));
        if (!"PENDING".equals(request.getStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT, "This faculty request has already been decided");
        if (approve) {
            if (users.findByEmail(request.getEmail()).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
            UserEntity faculty = users.save(new UserEntity(UUID.randomUUID().toString(), request.getName(), request.getEmail(),
                    request.getPasswordHash(), "faculty", request.getDepartment()));
            notifications.users(NotificationType.FACULTY_APPROVED, List.of(faculty.getId()), administrator.getId(),
                    "Faculty account approved", "Your faculty account was approved.", "/dashboard");
        }
        request.decide(approve ? "APPROVED" : "REJECTED", administrator.getId());
        notifications.admins(approve ? NotificationType.FACULTY_APPROVED : NotificationType.FACULTY_REJECTED,
                administrator.getId(), approve ? "Faculty request approved" : "Faculty request rejected",
                "The faculty account request for " + request.getName() + " was " + (approve ? "approved." : "rejected."),
                "/faculty-requests");
        return view(requests.save(request));
    }

    private static Map<String, Object> view(FacultyAccountRequestEntity request) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", request.getId()); result.put("name", request.getName());
        result.put("email", request.getEmail()); result.put("department", request.getDepartment());
        result.put("status", request.getStatus()); result.put("requestedAt", request.getRequestedAt());
        result.put("decidedAt", request.getDecidedAt());
        return result;
    }
}
