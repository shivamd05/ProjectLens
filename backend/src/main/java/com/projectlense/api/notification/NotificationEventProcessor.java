package com.projectlense.api.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class NotificationEventProcessor {
    private static final Logger log = LoggerFactory.getLogger(NotificationEventProcessor.class);
    private final NotificationEventRepository events;
    private final NotificationRepository notifications;
    private final NotificationPreferenceRepository preferences;
    private final UserRepository users;
    private final NotificationStream stream;
    private final ObjectMapper mapper;
    private final TransactionTemplate transactions;

    public NotificationEventProcessor(NotificationEventRepository events, NotificationRepository notifications,
            NotificationPreferenceRepository preferences, UserRepository users, NotificationStream stream,
            ObjectMapper mapper, TransactionTemplate transactions) {
        this.events = events;
        this.notifications = notifications;
        this.preferences = preferences;
        this.users = users;
        this.stream = stream;
        this.mapper = mapper;
        this.transactions = transactions;
    }

    @Scheduled(fixedDelayString = "${projectlense.notifications.processing-delay-ms:2000}",
               initialDelayString = "${projectlense.notifications.processing-initial-delay-ms:2000}")
    public void processPending() {
        for (String id : events.ready(Instant.now(), PageRequest.of(0, 50))) {
            Set<String> delivered;
            try {
                delivered = transactions.execute(status -> deliver(id));
            } catch (RuntimeException error) {
                log.warn("Notification event {} failed delivery ({})", id, error.getClass().getSimpleName());
                try {
                    transactions.executeWithoutResult(status -> events.lockEvent(id).ifPresent(event -> {
                        if (!"PENDING".equals(event.processingStatus)) return;
                        event.retryCount++;
                        event.nextRetryAt = Instant.now().plusSeconds(Math.min(3600, 1L << Math.min(event.retryCount, 12)));
                    }));
                } catch (RuntimeException retryError) {
                    log.warn("Could not update retry time for notification event {}", id);
                }
                continue;
            }
            if (delivered != null) stream.refresh(delivered);
        }
    }

    private Set<String> deliver(String id) {
        NotificationEvent event = events.lockEvent(id).orElse(null);
        Instant now = Instant.now();
        if (event == null || !"PENDING".equals(event.processingStatus) || event.nextRetryAt.isAfter(now))
            return Set.of();
        var delivery = decode(event.eventPayload);
        Set<String> delivered = new HashSet<>();
        if (delivery.expiresAt() == null || now.isBefore(delivery.expiresAt())) {
            boolean reminder = event.eventType == NotificationType.DEADLINE_REMINDER;
            Map<String, NotificationPreference> saved = preferences
                    .findByUserIdInAndCategory(delivery.recipients(), delivery.category()).stream()
                    .collect(Collectors.toMap(row -> row.userId, Function.identity()));
            String sender = event.actorId != null && users.existsById(event.actorId) ? event.actorId : null;
            Set<String> existing = notifications.deliveredRecipients(id);
            List<Notification> rows = new ArrayList<>();
            for (UserEntity user : users.findAllById(delivery.recipients())) {
                NotificationPreference preference = saved.get(user.getId());
                if (!delivery.category().essential() && preference != null
                        && (!preference.inAppEnabled || (reminder && !preference.reminderEnabled))) continue;
                if (existing.contains(user.getId())) continue;
                Notification row = new Notification();
                row.eventId = id;
                row.recipientId = user.getId();
                row.recipientRole = user.getRole();
                row.senderId = sender;
                row.type = event.eventType;
                row.category = delivery.category();
                row.priority = delivery.priority();
                row.title = delivery.title();
                row.message = delivery.message();
                row.groupId = delivery.groupId();
                row.projectId = delivery.projectId();
                row.referenceType = event.entityType;
                row.referenceId = event.entityId;
                row.actionUrl = NotificationService.actionUrl(user.getRole(), delivery.suffix());
                row.createdAt = event.createdAt;
                row.updatedAt = now;
                rows.add(row);
                delivered.add(user.getId());
            }
            notifications.saveAll(rows);
        }
        event.processingStatus = "PROCESSED";
        event.processedAt = now;
        return delivered;
    }

    private NotificationService.Delivery decode(String payload) {
        try { return mapper.readValue(payload, NotificationService.Delivery.class); }
        catch (JsonProcessingException error) {
            throw new IllegalStateException("Invalid notification event payload", error);
        }
    }
}
