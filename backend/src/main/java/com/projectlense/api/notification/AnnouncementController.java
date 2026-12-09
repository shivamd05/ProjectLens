package com.projectlense.api.notification;

import com.projectlense.api.entity.UserEntity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/admin/announcements")
public class AnnouncementController {
    private final AnnouncementService announcements;

    public AnnouncementController(AnnouncementService announcements) {
        this.announcements = announcements;
    }

    @GetMapping
    public Results<AnnouncementService.Details> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, Authentication auth) {
        requireAdmin(auth);
        return Results.from(announcements.list(page, size));
    }

    @GetMapping("/accounts")
    public Results<AnnouncementService.Account> accounts(@RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "0") int page, Authentication auth) {
        requireAdmin(auth);
        return Results.from(announcements.accounts(query, page));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnnouncementService.Details create(@Valid @RequestBody DraftRequest draft, Authentication auth) {
        return announcements.create(draft, requireAdmin(auth).getId());
    }

    @PutMapping("/{id}")
    public AnnouncementService.Details update(@PathVariable long id, @Valid @RequestBody DraftRequest draft,
            Authentication auth) {
        requireAdmin(auth);
        return announcements.update(id, draft);
    }

    @PostMapping("/{id}/publish")
    public AnnouncementService.Details publish(@PathVariable long id, Authentication auth) {
        return announcements.publish(id, requireAdmin(auth).getId());
    }

    @PostMapping("/{id}/unschedule")
    public AnnouncementService.Details unschedule(@PathVariable long id, Authentication auth) {
        requireAdmin(auth);
        return announcements.unschedule(id);
    }

    private static UserEntity requireAdmin(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof UserEntity user) || !"admin".equals(user.getRole()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access is required.");
        return user;
    }

    public record Results<T>(List<T> content, int number, int totalPages, long totalElements) {
        static <T> Results<T> from(Page<T> page) {
            return new Results<>(page.getContent(), page.getNumber(), page.getTotalPages(), page.getTotalElements());
        }
    }

    public record DraftRequest(@NotBlank @Size(max = 255) String title,
                               @NotBlank @Size(max = 4000) String message,
                               @NotNull NotificationCategory category,
                               @NotNull NotificationPriority priority,
                               @NotNull Announcement.Audience audience,
                               @Size(max = 20) String academicYear,
                               @Size(max = 10) String division,
                               @Positive Integer groupNumber,
                               @Size(max = 200) Set<@NotBlank @Size(max = 36) String> recipientIds,
                               Instant publishAt, Instant expiresAt) {}
}
