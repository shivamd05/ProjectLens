ALTER TABLE ai_evaluations
    ADD COLUMN generated_total_marks DECIMAL(5,2) NULL,
    ADD COLUMN generated_final_marks DECIMAL(6,2) NULL,
    ADD COLUMN score_adjustment_reason VARCHAR(1000) NULL,
    ADD COLUMN score_adjusted_by VARCHAR(36) NULL,
    ADD COLUMN score_adjusted_at TIMESTAMP(6) NULL;

UPDATE ai_evaluations
SET generated_total_marks = total_marks, generated_final_marks = final_marks
WHERE evaluation_status IN ('COMPLETED', 'APPROVED', 'REJECTED');

ALTER TABLE ai_evaluations
    ADD CONSTRAINT fk_ai_evaluation_score_adjusted_by
    FOREIGN KEY (score_adjusted_by) REFERENCES users(user_id);

CREATE TABLE ai_evaluation_score_edits (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    evaluation_id INT NOT NULL,
    old_ai_marks DECIMAL(5,2) NOT NULL,
    new_ai_marks DECIMAL(5,2) NOT NULL,
    old_final_marks DECIMAL(6,2) NOT NULL,
    new_final_marks DECIMAL(6,2) NOT NULL,
    update_reason VARCHAR(1000) NOT NULL,
    updated_by VARCHAR(36) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_score_edits_evaluation FOREIGN KEY (evaluation_id) REFERENCES ai_evaluations(evaluation_id),
    CONSTRAINT fk_score_edits_faculty FOREIGN KEY (updated_by) REFERENCES users(user_id),
    INDEX ix_score_edits_evaluation_date (evaluation_id, updated_at)
);
