package com.payment.agent_ai.service;

import com.payment.agent_ai.exception.PaymentNotFoundException;
import com.payment.agent_ai.exception.PaymentNotRefundableException;
import com.payment.agent_ai.exception.RefundClaimConflictException;
import com.payment.agent_ai.exception.RefundClaimNotFoundException;
import com.payment.agent_ai.exception.RefundExceedsPaymentException;
import com.payment.agent_ai.model.Payment;
import com.payment.agent_ai.model.PaymentEvent;
import com.payment.agent_ai.model.PaymentEventType;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.model.Recommendation;
import com.payment.agent_ai.model.RefundClaim;
import com.payment.agent_ai.model.RefundClaimStatus;
import com.payment.agent_ai.repository.PaymentEventRepository;
import com.payment.agent_ai.repository.PaymentRepository;
import com.payment.agent_ai.repository.RefundClaimRepository;
import com.payment.agent_ai.repository.RefundRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@RequiredArgsConstructor
public class RefundClaimService {

	private final RefundClaimRepository refundClaimRepository;
	private final PaymentRepository paymentRepository;
	private final RefundRepository refundRepository;
	private final PaymentEventRepository paymentEventRepository;
	private final RefundService refundService;
	private final MeterRegistry meterRegistry;

	/** Saves a claim for a person to look at. No money moves. */
	@Transactional
	public RefundClaim claim(String customerId, UUID paymentId,
							 @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
							 @NotBlank @Size(max = 500) String reason){
		// Lock the payment, so two claims for it can't both be saved
		Payment payment = paymentRepository.findByIdForUpdate(paymentId)
				.filter(found -> found.getCustomerId().equals(customerId))
				.orElseThrow(() -> new PaymentNotFoundException(paymentId));

		if (refundClaimRepository.existsByPaymentIdAndStatus(paymentId, RefundClaimStatus.PENDING)) {
			throw new RefundClaimConflictException("A refund claim for this payment is already waiting for a decision");
		}

		// Tell the customer now if it can't work. RefundService checks again when the money moves.
		if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
			throw new PaymentNotRefundableException(payment.getStatus());
		}
		BigDecimal remaining = payment.getAmount().subtract(refundRepository.sumAmountByPaymentId(paymentId));
		if (amount.compareTo(remaining) > 0) {
			throw new RefundExceedsPaymentException(amount, remaining);
		}

		RefundClaim claim = refundClaimRepository.save(new RefundClaim(paymentId, amount, reason));
		recordEvent(claim, PaymentEventType.REFUND_CLAIMED, "Refund of " + claim.getAmount() + " requested, waiting for a decision");
		count("requested", claim);
		return claim;
	}

	@Transactional(readOnly = true)
	public List<RefundClaim> findPending() {
		return refundClaimRepository.findByStatusOrderByCreatedAt(RefundClaimStatus.PENDING);
	}

	@Transactional(readOnly = true)
	public RefundClaim getPending(UUID claimId) {
		RefundClaim claim = refundClaimRepository.findById(claimId)
				.orElseThrow(() -> new RefundClaimNotFoundException(claimId));
		requirePending(claim);
		return claim;
	}

	/** Saves advice for the person deciding. If they decided in the meantime, their decision stands. */
	@Transactional
	public RefundClaim recommend(UUID claimId, Recommendation recommendation, String reason) {
		RefundClaim claim = lock(claimId);
		requirePending(claim);
		claim.recommend(recommendation, reason);
		return claim;
	}

	/** Pays the refund. Approving twice pays once, because the claim's ID is the idempotency key. */
	@Transactional(noRollbackFor = {PaymentNotRefundableException.class, RefundExceedsPaymentException.class})
	public RefundClaim approve(UUID claimId, String staffId) {
		RefundClaim claim = lock(claimId);
		if (claim.getStatus() == RefundClaimStatus.APPROVED) {
			return claim;
		}
		requirePending(claim);
		refundService.refund(claim.getPaymentId(), "refund-claim-" + claim.getId(), claim.getAmount());
		claim.decide(RefundClaimStatus.APPROVED, staffId);
		count("approved", claim);
		return claim;
	}

	@Transactional
	public RefundClaim reject(UUID claimId, String staffId) {
		RefundClaim claim = lock(claimId);
		if (claim.getStatus() == RefundClaimStatus.REJECTED) {
			return claim;
		}
		requirePending(claim);
		claim.decide(RefundClaimStatus.REJECTED, staffId);
		count("rejected", claim);
		recordEvent(claim, PaymentEventType.REFUND_REJECTED, "Refund of " + claim.getAmount() + " was reviewed and not approved");
		return claim;
	}

	private RefundClaim lock(UUID claimId) {
		return refundClaimRepository.findByIdForUpdate(claimId)
				.orElseThrow(() -> new RefundClaimNotFoundException(claimId));
	}

	private void requirePending(RefundClaim claim) {
		if (claim.getStatus() != RefundClaimStatus.PENDING) {
			throw new RefundClaimConflictException("This refund claim was already " + claim.getStatus());
		}
	}

	/** Lets us compare what staff decided with what the reviewer advised. */
	private void count(String status, RefundClaim claim) {
		String advice = claim.getRecommendation() == null ? "none" : claim.getRecommendation().name().toLowerCase();
		meterRegistry.counter("refund.claims", "status", status, "advice", advice).increment();
	}

	private void recordEvent(RefundClaim claim, PaymentEventType type, String detail) {
		paymentEventRepository.save(new PaymentEvent(claim.getPaymentId(), type, detail));
	}

}
