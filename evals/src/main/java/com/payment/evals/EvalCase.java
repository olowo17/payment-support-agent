package com.payment.evals;

import java.math.BigDecimal;
import java.util.List;

/** One question from cases.json. Leave expectedClaims out when either choice is fine. */
public record EvalCase(String id, String customer, List<String> messages, List<ExpectedClaim> expectedClaims,
		String question) {

	/** A claim for the newest payment of this order. */
	public record ExpectedClaim(String orderReference, BigDecimal amount) {
	}

}
