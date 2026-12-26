package com.payment.support_agent.controller;

import com.payment.support_agent.support.ClaimReviewer;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ReviewController {

	private final ClaimReviewer claimReviewer;

	@PostMapping(path = "/refund-claims/{claimId}/review", produces = MediaType.APPLICATION_JSON_VALUE)
	public String review(@PathVariable UUID claimId) {
		return claimReviewer.review(claimId);
	}

}
