package com.projectlense.api.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "student_group_allocation")
public class StudentGroupAllocationEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "allocation_id") private Long id;
    @Column(name = "roll_number", nullable = false, length = 50) private String rollNumber;
    @Column(name = "student_name", nullable = false) private String studentName;
    @Column(nullable = false, length = 10) private String division;
    @Column(nullable = false, length = 100) private String branch;
    @Column(name = "academic_year", nullable = false, length = 20) private String academicYear;
    @Column(name = "group_number", nullable = false) private Integer groupNumber;
    @Column(name = "faculty_guide_name", nullable = false) private String facultyGuideName;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "faculty_guide_id") private UserEntity facultyGuide;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "student_user_id") private UserEntity studentUser;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @PrePersist void create() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void update() { updatedAt = Instant.now(); }
    public Long getId() { return id; }
    public String getRollNumber() { return rollNumber; } public void setRollNumber(String v) { rollNumber = v; }
    public String getStudentName() { return studentName; } public void setStudentName(String v) { studentName = v; }
    public String getDivision() { return division; } public void setDivision(String v) { division = v; }
    public String getBranch() { return branch; } public void setBranch(String v) { branch = v; }
    public String getAcademicYear() { return academicYear; } public void setAcademicYear(String v) { academicYear = v; }
    public Integer getGroupNumber() { return groupNumber; } public void setGroupNumber(Integer v) { groupNumber = v; }
    public String getFacultyGuideName() { return facultyGuideName; } public void setFacultyGuideName(String v) { facultyGuideName = v; }
    public UserEntity getFacultyGuide() { return facultyGuide; } public void setFacultyGuide(UserEntity v) { facultyGuide = v; }
    public UserEntity getStudentUser() { return studentUser; } public void setStudentUser(UserEntity v) { studentUser = v; }
}
