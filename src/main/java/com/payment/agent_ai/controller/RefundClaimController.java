package com.payment.agent_ai.controller;

import com.payment.agent_ai.dto.RefundClaimRequest;
import com.payment.agent_ai.dto.RefundClaimResponse;
import com.payment.agent_ai.service.RefundClaimService;
import com.payment.agent_ai.support.ClaimReviewer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// X-Customer-Id and X-Staff-Id stand in for a real login, so this is for local use only.
@RestController
@RequiredArgsConstructor
public class RefundClaimController {

	private final RefundClaimService refundClaimService;
	private final ClaimReviewer claimReviewer;

	@PostMapping("/payments/{paymentId}/refund-claims")
	@ResponseStatus(HttpStatus.CREATED)
	public RefundClaimResponse claim(@PathVariable UUID paymentId,
			@RequestHeader("X-Customer-Id") @NotBlank String customerId,
			@Valid @RequestBody RefundClaimRequest request) {
		return RefundClaimResponse.from(
				refundClaimService.claim(customerId, paymentId, request.amount(), request.reason()));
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
	public RefundClaimResponse approve(@PathVariable UUID claimId,
			@RequestHeader("X-Staff-Id") @NotBlank @Size(max = 64) String staffId) {
		return RefundClaimResponse.from(refundClaimService.approve(claimId, staffId));
	}

	@PostMapping("/refund-claims/{claimId}/reject")
	public RefundClaimResponse reject(@PathVariable UUID claimId,
			@RequestHeader("X-Staff-Id") @NotBlank @Size(max = 64) String staffId) {
		return RefundClaimResponse.from(refundClaimService.reject(claimId, staffId));
	}

}
