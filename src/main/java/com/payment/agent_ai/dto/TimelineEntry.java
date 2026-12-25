package com.payment.agent_ai.dto;

import com.payment.agent_ai.model.PaymentEventType;
import java.time.Instant;

public record TimelineEntry(Instant at, PaymentEventType type, String detail) {
}