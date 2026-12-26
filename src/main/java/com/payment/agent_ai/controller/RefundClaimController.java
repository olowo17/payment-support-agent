package com.payment.agent_ai.controller;

import com.payment.agent_ai.dto.RefundClaimRequest;
import com.payment.agent_ai.dto.RefundClaimResponse;
import com.payment.agent_ai.service.RefundClaimService;
import com.payment.agent_ai.support.ClaimReviewer;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class RefundClaimController {

	private final RefundClaimService refundClaimService;
	private final ClaimReviewer claimReviewer;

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

}
