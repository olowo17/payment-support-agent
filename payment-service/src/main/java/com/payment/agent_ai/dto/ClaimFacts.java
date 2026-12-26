package com.payment.agent_ai.dto;

import com.payment.agent_ai.model.RefundClaimStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ClaimFacts(UUID claimId, UUID claimedPaymentId, BigDecimal claimedAmount, String uncheckedReason,
                         List<PaymentSummary> paymentsForThisOrder, List<ClaimSummary> claimsForThisOrderOldestFirst,
                         List<TimelineEntry> claimedPaymentTimeline) {

        public record ClaimSummary(UUID claimId, UUID paymentId, BigDecimal amount, RefundClaimStatus status) {
        }

}