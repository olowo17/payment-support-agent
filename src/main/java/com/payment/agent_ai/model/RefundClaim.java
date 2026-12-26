package com.payment.agent_ai.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "refund_claims")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefundClaim {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private UUID paymentId;

	private BigDecimal amount;

	private String reason;

	@Enumerated(EnumType.STRING)
	private RefundClaimStatus status;

	private String decidedBy;

	private Instant decidedAt;

	private Instant createdAt;

	@Enumerated(EnumType.STRING)
	private Recommendation recommendation;

	private String recommendationReason;

	public RefundClaim(UUID paymentId, BigDecimal amount, String reason) {
		this.paymentId = paymentId;
		this.amount = amount.setScale(2, RoundingMode.UNNECESSARY);
		this.reason = reason;
		this.status = RefundClaimStatus.PENDING;
		this.createdAt = Instant.now();
	}

	public void recommend(Recommendation recommendation, String reason) {
		this.recommendation = recommendation;
		this.recommendationReason = reason;
	}

	public void decide(RefundClaimStatus decision, String staffId) {
		this.status = decision;
		this.decidedBy = staffId;
		this.decidedAt = Instant.now();
	}

}
