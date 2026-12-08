package com.projectlense.api.repository;

import com.projectlense.api.entity.ProjectReviewCriterionMarkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProjectReviewCriterionMarkRepository extends JpaRepository<ProjectReviewCriterionMarkEntity, Integer> {
    List<ProjectReviewCriterionMarkEntity> findByReview_Id(Integer reviewId);
}
