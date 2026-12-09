package com.projectlense.api.notification;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Set;
import java.util.Optional;

interface NotificationRepository extends JpaRepository<Notification, Long>, JpaSpecificationExecutor<Notification> {
    long countByRecipientIdAndArchivedFalseAndReadFalse(String recipientId);
    @Query("select n.recipientId from Notification n where n.eventId = :event")
    Set<String> deliveredRecipients(@Param("event") String eventId);
    Optional<Notification> findByIdAndRecipientId(long id, String recipientId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notification n where n.id = :id and n.recipientId = :recipient")
    Optional<Notification> lockOwned(@Param("id") long id, @Param("recipient") String recipient);

    @Modifying
    @Query("""
            update Notification n set n.read = true, n.readAt = :now, n.updatedAt = :now
            where n.recipientId = :recipient and n.archived = false and n.read = false
            """)
    int readAll(@Param("recipient") String recipient, @Param("now") Instant now);
}
