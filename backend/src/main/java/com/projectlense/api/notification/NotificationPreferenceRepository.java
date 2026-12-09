package com.projectlense.api.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, Long> {
    List<NotificationPreference> findByUserId(String userId);
    List<NotificationPreference> findByUserIdInAndCategory(Collection<String> userIds, NotificationCategory category);
    Optional<NotificationPreference> findByUserIdAndCategory(String userId, NotificationCategory category);
}
