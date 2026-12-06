package com.projectlense.api.repository;

import com.projectlense.api.entity.FacultyAccountRequestEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface FacultyAccountRequestRepository extends JpaRepository<FacultyAccountRequestEntity, String> {
    boolean existsByEmailAndStatus(String email, String status);
    List<FacultyAccountRequestEntity> findAllByOrderByRequestedAtDesc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from FacultyAccountRequestEntity request where request.id = :id")
    Optional<FacultyAccountRequestEntity> findLockedById(@Param("id") String id);
}
