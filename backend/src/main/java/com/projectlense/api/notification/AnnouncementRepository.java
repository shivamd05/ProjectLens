package com.projectlense.api.notification;

import com.projectlense.api.entity.UserEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Announcement a where a.id = :id")
    Optional<Announcement> findForUpdate(@Param("id") long id);

    @Query("select a.id from Announcement a where a.status = :status and a.publishAt <= :now and a.id > :after order by a.id")
    List<Long> due(@Param("status") Announcement.Status status, @Param("now") Instant now,
                   @Param("after") long after, Pageable page);

    @Query("select u.id from UserEntity u where u.role in ('student','faculty','admin')")
    List<String> allRecipientIds();

    @Query("select u.id from UserEntity u where u.role = :role")
    List<String> recipientIdsByRole(@Param("role") String role);

    @Query("""
            select u.id from UserEntity u where u.role in ('student','faculty') and exists (
                select a.id from StudentGroupAllocationEntity a
                left join a.studentUser student
                left join a.facultyGuide guide
                where (student.id = u.id or guide.id = u.id)
                and (:year is null or a.academicYear = :year)
                and (:division is null or a.division = :division)
                and (:groupNumber is null or a.groupNumber = :groupNumber))
            """)
    List<String> allocatedRecipientIds(@Param("year") String year, @Param("division") String division,
                                       @Param("groupNumber") Integer groupNumber);

    @Query("""
            select u from UserEntity u where u.role in ('student','faculty','admin')
            and (locate(:term, lower(u.name)) > 0 or locate(:term, lower(u.email)) > 0)
            """)
    Page<UserEntity> findAccounts(@Param("term") String term, Pageable page);
}
