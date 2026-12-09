package com.projectlense.api.notification;

import com.projectlense.api.entity.UserEntity;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notifications;
    private final NotificationStream stream;

    public NotificationController(NotificationService notifications, NotificationStream stream) {
        this.notifications = notifications;
        this.stream = stream;
    }

    public record Inbox(List<NotificationDtos.Item> content, long totalElements, int totalPages, int number) {}

    @GetMapping
    public Inbox list(@AuthenticationPrincipal UserEntity user,
            @RequestParam(defaultValue = "ALL") NotificationDtos.Status status,
            @RequestParam(required = false) NotificationCategory category,
            @RequestParam(required = false) NotificationPriority priority,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        var result = notifications.list(id(user), status, category, priority, from, to, query, page, size);
        return new Inbox(result.getContent(), result.getTotalElements(), result.getTotalPages(), result.getNumber());
    }

    @GetMapping("/unread-count")
    public NotificationDtos.Count unreadCount(@AuthenticationPrincipal UserEntity user) {
        return new NotificationDtos.Count(notifications.count(id(user)));
    }

    @GetMapping("/{notificationId}")
    public NotificationDtos.Item get(@PathVariable long notificationId, @AuthenticationPrincipal UserEntity user) {
        return notifications.get(notificationId, id(user));
    }

    @PatchMapping("/{notificationId}/read")
    public NotificationDtos.Item read(@PathVariable long notificationId, @AuthenticationPrincipal UserEntity user) {
        return notifications.change(notificationId, id(user), true, null);
    }

    @PatchMapping("/{notificationId}/unread")
    public NotificationDtos.Item unread(@PathVariable long notificationId, @AuthenticationPrincipal UserEntity user) {
        return notifications.change(notificationId, id(user), false, null);
    }

    @PatchMapping("/{notificationId}/archive")
    public NotificationDtos.Item archive(@PathVariable long notificationId, @AuthenticationPrincipal UserEntity user) {
        return notifications.change(notificationId, id(user), null, true);
    }

    @PatchMapping("/{notificationId}/restore")
    public NotificationDtos.Item restore(@PathVariable long notificationId, @AuthenticationPrincipal UserEntity user) {
        return notifications.change(notificationId, id(user), null, false);
    }

    @PatchMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(@AuthenticationPrincipal UserEntity user) {
        notifications.readAll(id(user));
    }

    @GetMapping("/preferences")
    public List<NotificationDtos.Preference> preferences(@AuthenticationPrincipal UserEntity user) {
        return notifications.preferences(id(user));
    }

    @PutMapping("/preferences")
    public NotificationDtos.Preference preference(@AuthenticationPrincipal UserEntity user,
            @Valid @RequestBody NotificationDtos.Preference preference) {
        return notifications.updatePreference(id(user), preference);
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@AuthenticationPrincipal UserEntity user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Accel-Buffering", "no")
                .body(stream.connect(id(user)));
    }

    private static String id(UserEntity user) {
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        return user.getId();
    }
}
