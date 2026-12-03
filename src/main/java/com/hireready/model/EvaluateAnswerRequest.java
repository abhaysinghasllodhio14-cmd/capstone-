package com.hireready.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record EvaluateAnswerRequest(
        @NotBlank String sessionId,
        @NotBlank String questionId,
        @NotNull String question,
        @NotNull String answer) {
}
