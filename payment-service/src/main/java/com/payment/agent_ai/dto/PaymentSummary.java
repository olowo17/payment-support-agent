package com.payment.agent_ai.dto;

import com.payment.agent_ai.model.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentSummary(UUID paymentId, String orderReference, PaymentStatus status, String currency,
                BigDecimal amount, BigDecimal refunded, BigDecimal refundable, Instant createdAt) {
}