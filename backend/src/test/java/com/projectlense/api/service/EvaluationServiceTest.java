package com.projectlense.api.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EvaluationServiceTest {
    @Test
    void extractsActualRubricLimitsForOllamaResponseSchema() {
        String prompt = "Evaluate all criteria.\nEvaluation input JSON:\n"
                + "{\"criteria\":[{\"criterionId\":12,\"maximumMarks\":10},"
                + "{\"criterionId\":27,\"maximumMarks\":15.5}]}";
        assertEquals(Map.of(12, new BigDecimal("10"), 27, new BigDecimal("15.5")),
                EvaluationService.rubricCriterionLimits(prompt));
    }
}
