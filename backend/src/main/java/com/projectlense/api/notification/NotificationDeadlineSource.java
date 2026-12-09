package com.projectlense.api.notification;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * A workflow with a persisted schedule supplies only deadlines whose required action
 * remains pending. A changed due date naturally produces a new reminder series.
 */
public interface NotificationDeadlineSource {
    Collection<Deadline> pendingDeadlines(LocalDate today);

    record Deadline(String workflowKey, String entityId, LocalDate dueOn, String actionLabel,
                    List<String> recipientIds, String actionSuffix, NotificationCategory category) {}
}
