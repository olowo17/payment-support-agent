package com.payment.agent_ai.dto;

import com.payment.agent_ai.model.Recommendation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record RecommendationRequest(@NotNull Recommendation recommendation, @NotBlank String reason) {
}