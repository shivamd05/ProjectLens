-- Keep the existing project/stage record and unique constraint. Legacy individual
-- review JSON remains available for audit but does not count as a completed group review.
ALTER TABLE project_review_stages ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;
UPDATE project_review_stages SET review_name = 'Project Review 3 & 4', max_marks = 20.00
WHERE review_name = 'Project Review 3';
UPDATE project_review_stages SET is_active = FALSE WHERE review_name = 'Project Review 4';

ALTER TABLE project_reviews
    ADD COLUMN evaluation_status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    ADD COLUMN synopsis_submitted BOOLEAN NULL,
    ADD COLUMN field_visit_done BOOLEAN NULL,
    ADD COLUMN research_papers_reviewed INT NULL,
    ADD COLUMN academic_year VARCHAR(50) NULL,
    ADD COLUMN semester VARCHAR(20) NULL,
    ADD COLUMN submitted_at TIMESTAMP(6) NULL,
    ADD COLUMN updated_by VARCHAR(36) NULL;

CREATE TABLE project_review_criteria (
    criterion_id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    review_id INT NOT NULL,
    criterion_code VARCHAR(60) NOT NULL,
    criterion_name VARCHAR(255) NOT NULL,
    max_marks DECIMAL(5,2) NOT NULL,
    display_order INT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_project_review_criteria_stage FOREIGN KEY (review_id) REFERENCES project_review_stages(review_id),
    CONSTRAINT uq_project_review_criterion_code UNIQUE (review_id, criterion_code),
    CONSTRAINT ck_project_review_criterion_max CHECK (max_marks > 0),
    INDEX ix_project_review_criteria_order (review_id, display_order)
);

CREATE TABLE project_review_criterion_marks (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    project_review_id INT NOT NULL,
    criterion_id INT NOT NULL,
    faculty_awarded_marks DECIMAL(5,2) NOT NULL,
    faculty_remarks TEXT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_group_review_mark_review FOREIGN KEY (project_review_id) REFERENCES project_reviews(id),
    CONSTRAINT fk_group_review_mark_criterion FOREIGN KEY (criterion_id) REFERENCES project_review_criteria(criterion_id),
    CONSTRAINT uq_group_review_mark UNIQUE (project_review_id, criterion_id),
    CONSTRAINT ck_group_review_mark_nonnegative CHECK (faculty_awarded_marks >= 0)
);

CREATE TABLE project_review_marks_history (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    project_review_id INT NOT NULL,
    criterion_id INT NULL,
    old_marks DECIMAL(5,2) NULL,
    new_marks DECIMAL(5,2) NULL,
    old_total_marks DECIMAL(5,2) NOT NULL,
    new_total_marks DECIMAL(5,2) NOT NULL,
    updated_by VARCHAR(36) NOT NULL,
    update_reason VARCHAR(1000) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_group_review_history_review FOREIGN KEY (project_review_id) REFERENCES project_reviews(id),
    CONSTRAINT fk_group_review_history_criterion FOREIGN KEY (criterion_id) REFERENCES project_review_criteria(criterion_id),
    CONSTRAINT fk_group_review_history_user FOREIGN KEY (updated_by) REFERENCES users(user_id),
    INDEX ix_group_review_history_review_date (project_review_id, updated_at)
);

INSERT INTO project_review_criteria (review_id, criterion_code, criterion_name, max_marks, display_order)
SELECT s.review_id, c.code, c.name, c.max_marks, c.display_order
FROM project_review_stages s
JOIN (
 SELECT 'Project Review 1' stage, 'problemDefinition' code, 'Problem Definition and Scope of the Project' name, 3.00 max_marks, 1 display_order
 UNION ALL SELECT 'Project Review 1', 'existingSystems', 'Study of the Existing Systems', 3.00, 2
 UNION ALL SELECT 'Project Review 1', 'methodology', 'Methodology of the Proposed Work', 3.00, 3
 UNION ALL SELECT 'Project Review 1', 'feasibility', 'Feasibility of Project Proposal', 3.00, 4
 UNION ALL SELECT 'Project Review 1', 'attendance', 'Attendance', 3.00, 5
 UNION ALL SELECT 'Project Review 2', 'literatureReview', 'Literature Review and Research Gap', 3.00, 1
 UNION ALL SELECT 'Project Review 2', 'designDiagrams', 'Design Diagrams', 3.00, 2
 UNION ALL SELECT 'Project Review 2', 'papersReviewed', 'No. of Papers Reviewed (10-15 Papers)', 3.00, 3
 UNION ALL SELECT 'Project Review 2', 'fieldVisit', 'Field Visit Done', 3.00, 4
 UNION ALL SELECT 'Project Review 2', 'projectWorkbook', 'Project Workbook', 3.00, 5
 UNION ALL SELECT 'Project Review 3 & 4', 'domainAnalysis', 'Domain Analysis, Problem Categorization and Stakeholder Identification', 3.00, 1
 UNION ALL SELECT 'Project Review 3 & 4', 'requirements', 'Requirement Specification and Traceability', 4.00, 2
 UNION ALL SELECT 'Project Review 3 & 4', 'architecture', 'System Architecture and Module Integration', 3.00, 3
 UNION ALL SELECT 'Project Review 3 & 4', 'modeling', 'Structural and Behavioral Modeling', 4.00, 4
 UNION ALL SELECT 'Project Review 3 & 4', 'presentation', 'Project Presentation, Demonstration, Teamwork and Communication Skill', 3.00, 5
 UNION ALL SELECT 'Project Review 3 & 4', 'documentation', 'Documentation, Workbook and Project Report', 3.00, 6
) c ON c.stage = s.review_name;
