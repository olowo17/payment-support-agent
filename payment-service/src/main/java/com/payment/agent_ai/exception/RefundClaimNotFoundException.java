package com.payment.agent_ai.exception;

import java.util.UUID;

public class RefundClaimNotFoundException extends RuntimeException {

	public RefundClaimNotFoundException(UUID claimId) {
		super("Refund claim not found: " + claimId);
	}

}
