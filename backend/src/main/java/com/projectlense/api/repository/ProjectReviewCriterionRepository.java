package com.projectlense.api.repository;

import com.projectlense.api.entity.ProjectReviewCriterionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProjectReviewCriterionRepository extends JpaRepository<ProjectReviewCriterionEntity, Integer> {
    List<ProjectReviewCriterionEntity> findByStage_IdOrderByDisplayOrderAsc(Integer stageId);
}
