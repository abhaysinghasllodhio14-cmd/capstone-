package com.hireready.model;

import jakarta.validation.constraints.NotBlank;

public record FinalReportRequest(@NotBlank String sessionId) {
}
