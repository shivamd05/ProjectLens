package com.projectlense.api.repository;

import com.projectlense.api.entity.ProjectReviewMarksHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProjectReviewMarksHistoryRepository extends JpaRepository<ProjectReviewMarksHistoryEntity, Long> {
    List<ProjectReviewMarksHistoryEntity> findByReview_IdOrderByUpdatedAtDescIdDesc(Integer reviewId);
}
