package com.payment.agent_ai.dto;

import java.util.UUID;

public record ChatResponse(UUID conversationId, String reply) {
}
