package com.projectlense.api.service;

import com.projectlense.api.dto.ProjectWorkflowDtos;
import com.projectlense.api.entity.ProjectReviewStageEntity;
import com.projectlense.api.repository.ProjectReviewRepository;
import com.projectlense.api.repository.ProjectReviewStageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReviewStageService {
    private final ProjectReviewStageRepository stages;
    private final ProjectReviewRepository reviews;
    private final com.projectlense.api.repository.ProjectReviewCriterionRepository criteria;

    public ReviewStageService(ProjectReviewStageRepository stages, ProjectReviewRepository reviews,
                              com.projectlense.api.repository.ProjectReviewCriterionRepository criteria) {
        this.stages = stages;
        this.reviews = reviews;
        this.criteria = criteria;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() { return stages.findAllByOrderByIdAsc().stream().filter(ProjectReviewStageEntity::isActive).map(this::toMap).toList(); }

    @Transactional
    public Map<String, Object> update(Integer id, ProjectWorkflowDtos.ReviewStageUpdateRequest request) {
        ProjectReviewStageEntity stage = stages.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review stage not found"));
        if (!stage.isActive()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Review stage is inactive");
        var rubric = criteria.findByStage_IdOrderByDisplayOrderAsc(id);
        if (!rubric.isEmpty()) {
            var officialMaximum = rubric.stream().map(com.projectlense.api.entity.ProjectReviewCriterionEntity::getMaxMarks)
                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
            if (request.maxMarks().compareTo(officialMaximum) != 0)
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Review maximum must equal its criterion maximums: " + officialMaximum);
            return toMap(stage);
        }
        boolean wouldInvalidateExisting = reviews.findAll().stream()
                .filter(r -> r.getStage().getId().equals(id))
                .anyMatch(r -> r.getMarksObtained().compareTo(request.maxMarks()) > 0);
        if (wouldInvalidateExisting) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Maximum marks cannot be reduced below a mark already recorded for this stage");
        stage.setMaxMarks(request.maxMarks());
        return toMap(stages.save(stage));
    }

    private Map<String, Object> toMap(ProjectReviewStageEntity stage) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", stage.getId()); out.put("name", stage.getName()); out.put("maxMarks", stage.getMaxMarks());
        out.put("criteria", criteria.findByStage_IdOrderByDisplayOrderAsc(stage.getId()).stream().map(criterion ->
                Map.of("id", criterion.getId(), "name", criterion.getName(),
                        "maxMarks", criterion.getMaxMarks(), "displayOrder", criterion.getDisplayOrder())).toList());
        return out;
    }
}
