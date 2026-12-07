package com.projectlense.api.repository;

import com.projectlense.api.entity.StudentGroupApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StudentGroupApprovalRepository extends JpaRepository<StudentGroupApprovalEntity, Long> {
    List<StudentGroupApprovalEntity> findByAllocation_FacultyGuide_IdOrderByRequestedAtDesc(String facultyId);
    Optional<StudentGroupApprovalEntity> findByAllocation_Id(Long allocationId);
    List<StudentGroupApprovalEntity> findByAllocation_StudentUser_Id(String studentId);
}
