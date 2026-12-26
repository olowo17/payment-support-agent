package com.payment.agent_ai.dto;

import com.payment.agent_ai.model.Refund;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record RefundResponse(UUID id, UUID paymentId, BigDecimal amount, Instant createdAt) {

        public static RefundResponse from(Refund refund) {
                return new RefundResponse(refund.getId(), refund.getPaymentId(), refund.getAmount(), refund.getCreatedAt());
        }

}