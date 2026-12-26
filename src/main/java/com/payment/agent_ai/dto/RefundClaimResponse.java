package com.payment.agent_ai.dto;

import com.payment.agent_ai.model.RefundClaim;
import com.payment.agent_ai.model.RefundClaimStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record RefundClaimResponse(UUID id, UUID paymentId, BigDecimal amount, String reason, RefundClaimStatus status,
		String decidedBy, Instant createdAt) {

	public static RefundClaimResponse from(RefundClaim claim) {
		return new RefundClaimResponse(claim.getId(), claim.getPaymentId(), claim.getAmount(), claim.getReason(),
				claim.getStatus(), claim.getDecidedBy(), claim.getCreatedAt());
	}

}
