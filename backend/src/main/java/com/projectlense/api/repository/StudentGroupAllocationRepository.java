package com.projectlense.api.repository;

import com.projectlense.api.entity.StudentGroupAllocationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StudentGroupAllocationRepository extends JpaRepository<StudentGroupAllocationEntity, Long> {
    Optional<StudentGroupAllocationEntity> findByAcademicYearAndRollNumber(String academicYear, String rollNumber);
    List<StudentGroupAllocationEntity> findByAcademicYearAndDivisionAndGroupNumber(String academicYear, String division, Integer groupNumber);
    List<StudentGroupAllocationEntity> findByFacultyGuide_IdOrderByAcademicYearDescDivisionAscGroupNumberAsc(String facultyId);
    List<StudentGroupAllocationEntity> findByStudentUser_Id(String studentId);
}
