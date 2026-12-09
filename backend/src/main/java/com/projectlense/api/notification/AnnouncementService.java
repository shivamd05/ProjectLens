package com.projectlense.api.notification;

import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AnnouncementService {
    private static final Logger log = LoggerFactory.getLogger(AnnouncementService.class);
    private static final Set<String> PORTAL_ROLES = Set.of("student", "faculty", "admin");
    private final AnnouncementRepository repository;
    private final UserRepository users;
    private final NotificationService notifications;
    private final TransactionTemplate transactions;
    private final boolean schedulerEnabled;

    AnnouncementService(AnnouncementRepository repository, UserRepository users, NotificationService notifications,
                        PlatformTransactionManager transactionManager,
                        @Value("${projectlense.notifications.announcement-scheduler-enabled:true}") boolean schedulerEnabled) {
        this.repository = repository;
        this.users = users;
        this.notifications = notifications;
        this.transactions = new TransactionTemplate(transactionManager);
        this.schedulerEnabled = schedulerEnabled;
    }

    @Transactional(readOnly = true)
    public Page<Details> list(int page, int size) {
        if (page < 0 || page > 100_000 || size < 1 || size > 50) throw invalid("Invalid announcement page.");
        return repository.findAll(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")))
                .map(Details::from);
    }

    @Transactional(readOnly = true)
    public Page<Account> accounts(String term, int page) {
        if (page < 0 || page > 100_000 || term.length() > 150) throw invalid("Invalid account search.");
        return repository.findAccounts(term.strip().toLowerCase(Locale.ROOT),
                        PageRequest.of(page, 20, Sort.by("name", "id")))
                .map(Account::from);
    }

    @Transactional
    public Details create(AnnouncementController.DraftRequest draft, String authorId) {
        Instant now = Instant.now();
        validate(draft, now);
        Announcement announcement = new Announcement();
        applyDraft(announcement, draft, now);
        announcement.createdBy = authorId;
        announcement.createdAt = now;
        return Details.from(repository.save(announcement));
    }

    @Transactional
    public Details update(long id, AnnouncementController.DraftRequest draft) {
        Announcement announcement = getForUpdate(id);
        requireDraft(announcement);
        Instant now = Instant.now();
        validate(draft, now);
        applyDraft(announcement, draft, now);
        return Details.from(announcement);
    }

    @Transactional
    public Details publish(long id, String publisherId) {
        Announcement announcement = getForUpdate(id);
        if (announcement.status == Announcement.Status.PUBLISHED || announcement.status == Announcement.Status.SCHEDULED)
            return Details.from(announcement);
        requireDraft(announcement);

        Instant now = Instant.now();
        if (isExpired(announcement, now)) throw invalid("The expiration time has passed.");
        Collection<String> ids = recipients(announcement);
        if (ids.isEmpty())
            throw invalid("No accounts match this audience.");
        announcement.publishedBy = publisherId;
        if (announcement.publishAt != null && announcement.publishAt.isAfter(now)) {
            announcement.status = Announcement.Status.SCHEDULED;
            announcement.updatedAt = now;
        } else {
            deliver(announcement, ids, now);
        }
        return Details.from(announcement);
    }

    @Transactional
    public Details unschedule(long id) {
        Announcement announcement = getForUpdate(id);
        if (announcement.status != Announcement.Status.SCHEDULED)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only scheduled announcements can return to draft.");
        announcement.status = Announcement.Status.DRAFT;
        announcement.publishedBy = null;
        announcement.updatedAt = Instant.now();
        return Details.from(announcement);
    }

    @Scheduled(fixedDelayString = "${projectlense.notifications.announcement-scheduler-delay-ms:30000}")
    public void publishDue() {
        if (!schedulerEnabled) return;
        Instant now = Instant.now();
        long after = 0;
        for (int batch = 0; batch < 10; batch++) {
            List<Long> dueIds = repository.due(Announcement.Status.SCHEDULED, now, after, PageRequest.of(0, 50));
            if (dueIds.isEmpty()) break;
            for (Long id : dueIds) {
                try {
                    transactions.executeWithoutResult(status -> publishIfDue(id, now));
                } catch (RuntimeException error) {
                    log.warn("Could not publish scheduled announcement {}", id, error);
                }
            }
            after = dueIds.getLast();
        }
    }

    private void publishIfDue(long id, Instant now) {
        Announcement announcement = getForUpdate(id);
        if (announcement.status != Announcement.Status.SCHEDULED || announcement.publishAt.isAfter(now)) return;
        if (isExpired(announcement, now)) {
            announcement.status = Announcement.Status.EXPIRED;
            announcement.updatedAt = now;
            return;
        }
        deliver(announcement, recipients(announcement), now);
    }

    private void deliver(Announcement announcement, Collection<String> ids, Instant now) {
        if (!ids.isEmpty()) {
            notifications.users("announcement-" + announcement.id, NotificationType.ANNOUNCEMENT, ids,
                    announcement.publishedBy, announcement.title, announcement.message, null,
                    announcement.priority, announcement.category, announcement.expiresAt);
        }
        announcement.status = Announcement.Status.PUBLISHED;
        announcement.publishedAt = now;
        announcement.updatedAt = now;
        announcement.recipientCount = ids.size();
    }

    private Collection<String> recipients(Announcement announcement) {
        return switch (announcement.audience) {
            case ALL -> repository.allRecipientIds();
            case STUDENTS -> repository.recipientIdsByRole("student");
            case FACULTY -> repository.recipientIdsByRole("faculty");
            case DIVISION, ACADEMIC_YEAR, GROUP -> repository.allocatedRecipientIds(
                    announcement.academicYear, announcement.division, announcement.groupNumber);
            case USERS -> announcement.recipientIds;
        };
    }

    private static void applyDraft(Announcement announcement, AnnouncementController.DraftRequest draft, Instant now) {
        var audience = draft.audience();
        announcement.title = draft.title().strip();
        announcement.message = draft.message().strip();
        announcement.category = draft.category();
        announcement.priority = draft.priority();
        announcement.audience = audience;
        announcement.academicYear = audience == Announcement.Audience.GROUP || audience == Announcement.Audience.ACADEMIC_YEAR
                ? draft.academicYear().strip() : null;
        announcement.division = audience == Announcement.Audience.GROUP || audience == Announcement.Audience.DIVISION
                ? draft.division().strip().toUpperCase(Locale.ROOT) : null;
        announcement.groupNumber = audience == Announcement.Audience.GROUP ? draft.groupNumber() : null;
        announcement.recipientIds.clear();
        if (audience == Announcement.Audience.USERS) announcement.recipientIds.addAll(draft.recipientIds());
        announcement.publishAt = draft.publishAt();
        announcement.expiresAt = draft.expiresAt();
        announcement.updatedAt = now;
    }

    private void validate(AnnouncementController.DraftRequest draft, Instant now) {
        if (!List.of(NotificationCategory.ANNOUNCEMENT, NotificationCategory.DEADLINE, NotificationCategory.SYSTEM)
                .contains(draft.category()))
            throw invalid("Select Announcement, Deadline or System as the category.");
        if (draft.expiresAt() != null && (!draft.expiresAt().isAfter(now)
                || (draft.publishAt() != null && !draft.expiresAt().isAfter(draft.publishAt()))))
            throw invalid("Expiration must be after the publish time and the current time.");
        switch (draft.audience()) {
            case DIVISION -> requireText(draft.division(), "Division");
            case ACADEMIC_YEAR -> requireText(draft.academicYear(), "Academic year");
            case GROUP -> {
                requireText(draft.division(), "Division");
                requireText(draft.academicYear(), "Academic year");
                if (draft.groupNumber() == null) throw invalid("Group number is required.");
            }
            case USERS -> {
                if (draft.recipientIds() == null || draft.recipientIds().isEmpty())
                    throw invalid("Select at least one account.");
                var selected = users.findAllById(draft.recipientIds());
                if (selected.size() != draft.recipientIds().size()
                        || selected.stream().anyMatch(user -> !PORTAL_ROLES.contains(user.getRole())))
                    throw invalid("One or more selected accounts are unavailable.");
            }
            default -> { }
        }
    }

    private Announcement getForUpdate(long id) {
        return repository.findForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found."));
    }

    private static void requireDraft(Announcement announcement) {
        if (announcement.status != Announcement.Status.DRAFT)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only drafts can be changed.");
    }

    private static boolean isExpired(Announcement announcement, Instant now) {
        return announcement.expiresAt != null && !announcement.expiresAt.isAfter(now);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) throw invalid(field + " is required.");
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public record Details(Long id, String title, String message, NotificationCategory category,
                          NotificationPriority priority, Announcement.Audience audience, String academicYear,
                          String division, Integer groupNumber, List<String> recipientIds, Announcement.Status status,
                          Instant publishAt, Instant expiresAt, Instant publishedAt, Integer recipientCount,
                          Instant createdAt, Instant updatedAt) {
        static Details from(Announcement announcement) {
            return new Details(announcement.id, announcement.title, announcement.message, announcement.category,
                    announcement.priority, announcement.audience, announcement.academicYear, announcement.division,
                    announcement.groupNumber, List.copyOf(announcement.recipientIds), announcement.status,
                    announcement.publishAt, announcement.expiresAt, announcement.publishedAt,
                    announcement.recipientCount, announcement.createdAt, announcement.updatedAt);
        }
    }

    public record Account(String id, String name, String email, String role) {
        static Account from(UserEntity user) {
            return new Account(user.getId(), user.getName(), user.getEmail(), user.getRole());
        }
    }
}
