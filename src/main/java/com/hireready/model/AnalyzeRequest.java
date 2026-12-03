package com.hireready.model;

import jakarta.validation.constraints.NotBlank;

public record AnalyzeRequest(
        @NotBlank String sessionId,
        @NotBlank String targetRole) {
}
