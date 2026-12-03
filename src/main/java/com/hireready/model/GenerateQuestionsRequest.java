package com.hireready.model;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record GenerateQuestionsRequest(
        @NotBlank String sessionId,
        @NotBlank String targetRole,
        String experienceLevel,               // fresher | mid | senior
        @Min(3) @Max(12) Integer numQuestions,
        List<String> focusAreas) {

    public GenerateQuestionsRequest {
        if (experienceLevel == null || experienceLevel.isBlank()) experienceLevel = "fresher";
        if (numQuestions == null) numQuestions = 6;
        if (focusAreas == null || focusAreas.isEmpty()) {
            focusAreas = List.of("technical", "project", "behavioral");
        }
    }
}
