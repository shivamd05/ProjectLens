package com.projectlense.api.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.projectlense.api.entity.ProjectEntity;
import com.projectlense.api.entity.StudentGroupAllocationEntity;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.repository.ProjectDataRepository;
import com.projectlense.api.repository.StudentGroupAllocationRepository;
import com.projectlense.api.repository.StudentGroupApprovalRepository;
import com.projectlense.api.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class NotificationService {
    private static final Set<String> ROLE_NAMES = Set.of("admin", "faculty", "student");
    private static final Map<String, Set<String>> ACTIONS = Map.of(
            "student", Set.of("/dashboard", "/projects", "/evaluations", "/feedback", "/profile", "/submit"),
            "faculty", Set.of("/dashboard", "/projects", "/evaluations", "/feedback", "/profile", "/reviews", "/student-approvals"),
            "admin", Set.of("/dashboard", "/projects", "/evaluations", "/allocations", "/faculty-requests",
                    "/users", "/rubrics", "/settings", "/profile", "/announcements"));

    private final NotificationRepository notifications;
    private final NotificationPreferenceRepository preferences;
    private final NotificationEventRepository events;
    private final UserRepository users;
    private final ProjectDataRepository projects;
    private final StudentGroupAllocationRepository allocations;
    private final StudentGroupApprovalRepository approvals;
    private final NotificationStream stream;
    private final ObjectMapper mapper;
    private final EntityManager entityManager;
    private final ZoneId zone;

    public NotificationService(NotificationRepository notifications, NotificationPreferenceRepository preferences,
            NotificationEventRepository events, UserRepository users, ProjectDataRepository projects,
            StudentGroupAllocationRepository allocations, StudentGroupApprovalRepository approvals,
            NotificationStream stream, ObjectMapper mapper, EntityManager entityManager,
            @Value("${projectlense.notifications.timezone:Asia/Kolkata}") String timezone) {
        this.notifications = notifications;
        this.preferences = preferences;
        this.events = events;
        this.users = users;
        this.projects = projects;
        this.allocations = allocations;
        this.approvals = approvals;
        this.stream = stream;
        this.mapper = mapper;
        this.entityManager = entityManager;
        this.zone = ZoneId.of(timezone);
    }

    @Transactional
    public void project(NotificationType type, String projectId, String actorId, String title, String message,
                        boolean students, boolean faculty, boolean admins) {
        projects.findById(projectId).ifPresent(project -> {
            var recipients = projectRecipients(project, students, faculty, admins);
            String suffix = projectId.matches("[a-zA-Z0-9_-]{1,64}") ? "/projects/" + projectId : null;
            enqueue(UUID.randomUUID().toString(), type, recipients, actorId, title, message, suffix,
                    type.priority, type.category, parseGroup(project.getGroupNumber()), projectId, null);
        });
    }

    @Transactional
    public void group(NotificationType type, String year, String division, int groupNumber, String actorId,
                      String title, String message, boolean students, boolean faculty) {
        Set<String> recipients = new LinkedHashSet<>();
        for (var row : allocations.findByAcademicYearAndDivisionAndGroupNumber(year, division, groupNumber)) {
            if (students && row.getStudentUser() != null) recipients.add(row.getStudentUser().getId());
            if (faculty && row.getFacultyGuide() != null) recipients.add(row.getFacultyGuide().getId());
        }
        enqueue(UUID.randomUUID().toString(), type, recipients, actorId, title, message, "/dashboard",
                type.priority, type.category, groupNumber, null, null);
    }

    @Transactional
    public void users(NotificationType type, Collection<String> recipientIds, String actorId,
                      String title, String message, String actionSuffix) {
        enqueue(UUID.randomUUID().toString(), type, recipientIds, actorId, title, message, actionSuffix,
                type.priority, type.category, null, null, null);
    }

    @Transactional
    public void users(String eventId, NotificationType type, Collection<String> recipientIds, String actorId,
                      String title, String message, String actionSuffix, NotificationPriority priority,
                      NotificationCategory category, Instant expiresAt) {
        enqueue(eventId, type, recipientIds, actorId, title, message, actionSuffix, priority, category, null, null, expiresAt);
    }

    @Transactional
    public void admins(NotificationType type, String actorId, String title, String message, String adminSuffix) {
        List<String> ids = users.findAllByRoleOrderByNameAsc("admin").stream().map(UserEntity::getId).toList();
        users(type, ids, actorId, title, message, adminSuffix);
    }

    Set<String> projectRecipients(ProjectEntity project, boolean students, boolean faculty, boolean admins) {
        Set<String> result = new LinkedHashSet<>();
        JsonNode data = payload(project);
        String guideId = data.path("faculty_id").asText(null);
        if (faculty) {
            if (guideId != null && !guideId.isBlank()) result.add(guideId);
            else if (project.getFacultyCoordinator() != null) {
                String coordinator = project.getFacultyCoordinator().strip();
                var guide = coordinator.length() == 36 ? users.findById(coordinator) : Optional.<UserEntity>empty();
                if (guide.isEmpty() && coordinator.contains("@"))
                    guide = users.findByEmail(coordinator.toLowerCase(Locale.ROOT));
                guide.filter(user -> "faculty".equals(user.getRole())).ifPresent(user -> result.add(user.getId()));
            }
        }
        if (admins) users.findAllByRoleOrderByNameAsc("admin").forEach(admin -> result.add(admin.getId()));
        if (!students) return result;
        String owner = data.path("student_id").asText(data.path("studentId").asText(null));
        if (owner != null) result.add(owner);
        project.getMembers().forEach(member -> result.add(member.getStudentId()));
        Integer group = parseGroup(project.getGroupNumber());
        String division = data.path("division").asText("");
        if (group != null && !division.isBlank() && guideId != null) {
            for (StudentGroupAllocationEntity row : allocations.findByAcademicYearAndDivisionAndGroupNumber(
                    project.getAcademicYear(), division, group)) {
                if (row.getFacultyGuide() != null && guideId.equals(row.getFacultyGuide().getId())
                        && row.getStudentUser() != null && approvals.findByAllocation_Id(row.getId())
                        .filter(approval -> approval.getStudent().getId().equals(row.getStudentUser().getId())
                                && "APPROVED".equals(approval.getStatus())).isPresent()) {
                    result.add(row.getStudentUser().getId());
                }
            }
        }
        return result;
    }

    private JsonNode payload(ProjectEntity project) {
        try {
            String json = project.getApiPayloadJson();
            if (json != null && !json.isBlank()) return mapper.readTree(json);
        } catch (JsonProcessingException ignored) {
            // Older projects may not have a structured portal payload.
        }
        return mapper.createObjectNode();
    }

    private static Integer parseGroup(String group) {
        if (group == null) return null;
        try { return Integer.valueOf(group); }
        catch (NumberFormatException ignored) { return null; }
    }

    private void enqueue(String eventId, NotificationType type, Collection<String> recipientIds,
                         String actorId, String title, String message, String suffix, NotificationPriority priority,
                         NotificationCategory category, Integer groupId, String projectId, Instant expiresAt) {
        List<String> ids = recipientIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty() || events.existsById(eventId)) return;
        NotificationEvent event = new NotificationEvent();
        event.id = eventId;
        event.eventType = type;
        event.actorId = actorId;
        event.entityType = projectId != null ? "PROJECT" : groupId != null ? "GROUP" : null;
        event.entityId = projectId != null ? projectId : groupId != null ? groupId.toString() : null;
        event.createdAt = Instant.now();
        event.nextRetryAt = event.createdAt;
        try {
            event.eventPayload = mapper.writeValueAsString(new Delivery(ids, clip(title, 255), clip(message, 6000),
                    suffix, priority, category, groupId, projectId, expiresAt));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Could not encode notification event", error);
        }
        entityManager.persist(event);
    }

    private static String clip(String value, int max) {
        String trimmed = value.strip();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    static String actionUrl(String role, String suffix) {
        if (suffix == null || !ROLE_NAMES.contains(role)) return null;
        if (ACTIONS.get(role).contains(suffix) || suffix.matches("/projects/[a-zA-Z0-9_-]{1,64}"))
            return "/" + role + suffix;
        return null;
    }

    record Delivery(List<String> recipients, String title, String message, String suffix,
                    NotificationPriority priority, NotificationCategory category, Integer groupId,
                    String projectId, Instant expiresAt) {}

    @Transactional(readOnly = true)
    Page<NotificationDtos.Item> list(String user, NotificationDtos.Status status, NotificationCategory category,
            NotificationPriority priority, LocalDate from, LocalDate to, String query, int page, int size) {
        if (page < 0 || page > 100_000 || size < 1 || size > 100 || (query != null && query.length() > 200)
                || (from != null && to != null && from.isAfter(to)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid notification filters or pagination");
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return notifications.findAll((root, criteria, builder) -> {
            List<Predicate> filters = new ArrayList<>();
            filters.add(builder.equal(root.get("recipientId"), user));
            filters.add(builder.equal(root.get("archived"), status == NotificationDtos.Status.ARCHIVED));
            if (status == NotificationDtos.Status.UNREAD) filters.add(builder.isFalse(root.get("read")));
            if (category != null) filters.add(builder.equal(root.get("category"), category));
            if (priority != null) filters.add(builder.equal(root.get("priority"), priority));
            if (from != null) filters.add(builder.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay(zone).toInstant()));
            if (to != null) filters.add(builder.lessThan(root.get("createdAt"), to.plusDays(1).atStartOfDay(zone).toInstant()));
            if (query != null && !query.isBlank()) {
                String search = query.strip().toLowerCase(Locale.ROOT);
                filters.add(builder.or(builder.gt(builder.locate(builder.lower(root.get("title")), search), 0),
                        builder.gt(builder.locate(builder.lower(root.get("message")), search), 0)));
            }
            return builder.and(filters.toArray(Predicate[]::new));
        }, pageable).map(NotificationDtos.Item::from);
    }

    @Transactional(readOnly = true)
    long count(String user) {
        return notifications.countByRecipientIdAndArchivedFalseAndReadFalse(user);
    }

    @Transactional(readOnly = true)
    NotificationDtos.Item get(long id, String user) {
        return NotificationDtos.Item.from(notifications.findByIdAndRecipientId(id, user).orElseThrow(NotificationService::missing));
    }

    @Transactional
    NotificationDtos.Item change(long id, String user, Boolean read, Boolean archived) {
        Notification n = notifications.lockOwned(id, user).orElseThrow(NotificationService::missing);
        Instant now = Instant.now();
        if (read != null && n.read != read) {
            n.read = read;
            n.readAt = read ? now : null;
            n.updatedAt = now;
        }
        if (archived != null && n.archived != archived) {
            n.archived = archived;
            n.archivedAt = archived ? now : null;
            n.updatedAt = now;
        }
        refreshAfterCommit(user);
        return NotificationDtos.Item.from(n);
    }

    @Transactional
    void readAll(String user) {
        if (notifications.readAll(user, Instant.now()) > 0) refreshAfterCommit(user);
    }

    @Transactional(readOnly = true)
    List<NotificationDtos.Preference> preferences(String user) {
        Map<NotificationCategory, NotificationPreference> saved = new EnumMap<>(NotificationCategory.class);
        preferences.findByUserId(user).forEach(row -> saved.put(row.category, row));
        return Arrays.stream(NotificationCategory.values()).map(category -> preference(category, saved.get(category))).toList();
    }

    @Transactional
    NotificationDtos.Preference updatePreference(String user, NotificationDtos.Preference request) {
        // Serialize the first write to a category across multiple browser tabs.
        entityManager.find(UserEntity.class, user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        NotificationCategory category = request.category();
        NotificationPreference row = preferences.findByUserIdAndCategory(user, category).orElseGet(() -> {
            var created = new NotificationPreference();
            created.userId = user;
            created.category = category;
            created.createdAt = Instant.now();
            return created;
        });
        row.inAppEnabled = category.essential() || request.inAppEnabled();
        row.reminderEnabled = category.essential() || request.reminderEnabled();
        row.emailEnabled = false;
        row.updatedAt = Instant.now();
        return preference(category, preferences.save(row));
    }

    private static NotificationDtos.Preference preference(NotificationCategory category, NotificationPreference row) {
        return new NotificationDtos.Preference(category, category.essential() || row == null || row.inAppEnabled,
                category.essential() || row == null || row.reminderEnabled, false, category.essential());
    }

    private void refreshAfterCommit(String user) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { stream.refresh(List.of(user)); }
        });
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found");
    }
}
