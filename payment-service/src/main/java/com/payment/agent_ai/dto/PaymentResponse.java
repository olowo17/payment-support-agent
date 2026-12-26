package com.payment.agent_ai.dto;

import com.payment.agent_ai.model.Payment;
import com.payment.agent_ai.model.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(UUID id, String customerId, String orderReference, BigDecimal amount, String currency,
                              PaymentStatus status, Instant createdAt) {
        public static PaymentResponse from(Payment payment) {
                return new PaymentResponse(payment.getId(), payment.getCustomerId(), payment.getOrderReference(),
                        payment.getAmount(), payment.getCurrency(), payment.getStatus(), payment.getCreatedAt());
        }

}