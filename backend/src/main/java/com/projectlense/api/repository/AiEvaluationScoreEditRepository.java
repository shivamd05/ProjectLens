package com.projectlense.api.repository;

import com.projectlense.api.entity.AiEvaluationScoreEditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AiEvaluationScoreEditRepository extends JpaRepository<AiEvaluationScoreEditEntity, Long> {
    List<AiEvaluationScoreEditEntity> findByEvaluation_IdOrderByUpdatedAtDescIdDesc(Integer evaluationId);
}
