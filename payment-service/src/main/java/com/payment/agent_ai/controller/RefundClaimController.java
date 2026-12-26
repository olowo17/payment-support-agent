package com.payment.agent_ai.controller;

import com.payment.agent_ai.dto.ClaimFacts;
import com.payment.agent_ai.dto.RecommendationRequest;
import com.payment.agent_ai.dto.RefundClaimRequest;
import com.payment.agent_ai.dto.RefundClaimResponse;
import com.payment.agent_ai.service.ClaimFactsService;
import com.payment.agent_ai.service.RefundClaimService;
import com.payment.agent_ai.support.ClaimReviewer;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class RefundClaimController {

	private final RefundClaimService refundClaimService;
	private final ClaimReviewer claimReviewer;
	private final ClaimFactsService claimFactsService;

	@PostMapping("/payments/{paymentId}/refund-claims")
	@ResponseStatus(HttpStatus.CREATED)
	public RefundClaimResponse claim(@PathVariable UUID paymentId, Principal customer,
			@Valid @RequestBody RefundClaimRequest request) {
		return RefundClaimResponse.from(
				refundClaimService.claim(customer.getName(), paymentId, request.amount(), request.reason()));
	}

	@GetMapping("/refund-claims")
	public List<RefundClaimResponse> findPending() {
		return refundClaimService.findPending().stream().map(RefundClaimResponse::from).toList();
	}

	@PostMapping("/refund-claims/{claimId}/review")
	public RefundClaimResponse review(@PathVariable UUID claimId) {
		return RefundClaimResponse.from(claimReviewer.review(claimId));
	}

	@PostMapping("/refund-claims/{claimId}/approve")
	public RefundClaimResponse approve(@PathVariable UUID claimId, Principal staff) {
		return RefundClaimResponse.from(refundClaimService.approve(claimId, staff.getName()));
	}

	@PostMapping("/refund-claims/{claimId}/reject")
	public RefundClaimResponse reject(@PathVariable UUID claimId, Principal staff) {
		return RefundClaimResponse.from(refundClaimService.reject(claimId, staff.getName()));
	}

	@GetMapping("/refund-claims/{claimId}/facts")
	public ClaimFacts getFacts(@PathVariable UUID claimId) {
		return claimFactsService.factsFor(claimId);
	}

	/** Saves advice for the person deciding. It doesn't decide the claim. */
	@PutMapping("/refund-claims/{claimId}/recommendation")
	public RefundClaimResponse recommend(@PathVariable UUID claimId, @Valid @RequestBody RecommendationRequest request) {
		return RefundClaimResponse.from(
				refundClaimService.recommend(claimId, request.recommendation(), request.reason()));
	}

}
