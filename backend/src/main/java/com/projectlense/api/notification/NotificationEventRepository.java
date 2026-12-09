package com.projectlense.api.notification;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

interface NotificationEventRepository extends JpaRepository<NotificationEvent, String> {
    @Query("""
            select e.id from NotificationEvent e where e.processingStatus = 'PENDING'
            and e.nextRetryAt <= :now order by e.nextRetryAt, e.createdAt
            """)
    List<String> ready(@Param("now") Instant now, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from NotificationEvent e where e.id = :id")
    Optional<NotificationEvent> lockEvent(@Param("id") String id);
}
