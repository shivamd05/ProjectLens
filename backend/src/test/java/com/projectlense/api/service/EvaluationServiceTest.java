package com.projectlense.api.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvaluationServiceTest {
    @Test
    void extractsActualRubricLimitsForOllamaResponseSchema() {
        String prompt = "Evaluate all criteria.\nEvaluation input JSON:\n"
                + "{\"criteria\":[{\"criterionId\":12,\"maximumMarks\":10},"
                + "{\"criterionId\":27,\"maximumMarks\":15.5}]}";
        assertEquals(Map.of(12, new BigDecimal("10"), 27, new BigDecimal("15.5")),
                EvaluationService.rubricCriterionLimits(prompt));
    }

    @Test
    void compactsLongLocalEvidenceWhileKeepingRubricAndBothEnds() throws Exception {
        String evidence = "START" + "a".repeat(15_000) + "MIDDLE" + "b".repeat(15_000) + "END";
        String input = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of(
                "criteria", java.util.List.of(Map.of("criterionId", 12, "maximumMarks", 10)),
                "availableEvidence", evidence));
        String compact = EvaluationService.compactOllamaPrompt("Rules\nEvaluation input JSON:\n" + input);
        String compactEvidence = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(compact.substring(compact.indexOf("Evaluation input JSON:") + "Evaluation input JSON:".length()))
                .path("availableEvidence").asText();
        assertEquals(Map.of(12, new BigDecimal("10")), EvaluationService.rubricCriterionLimits(compact));
        assertTrue(compactEvidence.startsWith("START"));
        assertTrue(compactEvidence.endsWith("END"));
        assertFalse(compactEvidence.contains("MIDDLE"));
        assertTrue(compact.length() < input.length());
    }
}
