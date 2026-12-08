ALTER TABLE project_reviews ADD COLUMN student_marks_json LONGTEXT NULL;

UPDATE project_review_stages SET max_marks = 15.00 WHERE review_name IN ('Project Review 1', 'Project Review 2');
UPDATE project_review_stages SET max_marks = 20.00 WHERE review_name = 'Project Review 3';
INSERT INTO project_review_stages (review_name, max_marks) VALUES ('Project Review 4', 20.00)
ON DUPLICATE KEY UPDATE max_marks = 20.00;

ALTER TABLE ai_evaluations
    ADD COLUMN review_marks DECIMAL(6,2) NULL,
    ADD COLUMN review_maximum_marks DECIMAL(6,2) NULL,
    ADD COLUMN final_marks DECIMAL(6,2) NULL;
