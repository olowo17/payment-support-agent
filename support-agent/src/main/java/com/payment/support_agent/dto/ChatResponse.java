package com.payment.support_agent.dto;

import java.util.UUID;

public record ChatResponse(UUID conversationId, String reply) {
}
