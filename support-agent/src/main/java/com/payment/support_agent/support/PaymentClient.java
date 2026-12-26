package com.payment.support_agent.support;

import com.payment.support_agent.model.Recommendation;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Calls payment-service over REST for the reviewer, as whoever is logged in here. Replies stay as JSON, because Claude reads them as they are. */
@Component
public class PaymentClient {

	private record RecommendationRequest(Recommendation recommendation, String reason) {
	}

	private final RestClient restClient;

	public PaymentClient(RestClient.Builder builder, @Value("${payment-service.url}") String url,
			HttpServletRequest currentRequest) {
		this.restClient = builder
				.baseUrl(url)
				.requestInterceptor((request, body, execution) -> {
					// Pass the login on, so payment-service decides what this person can see
					request.getHeaders().set(HttpHeaders.AUTHORIZATION, currentRequest.getHeader(HttpHeaders.AUTHORIZATION));
					return execution.execute(request, body);
				})
				.build();
	}

	public String getClaimFacts(UUID claimId) {
		return restClient.get().uri("/refund-claims/{id}/facts", claimId).retrieve().body(String.class);
	}

	public String recommend(UUID claimId, Recommendation recommendation, String reason) {
		return restClient.put().uri("/refund-claims/{id}/recommendation", claimId)
				.body(new RecommendationRequest(recommendation, reason))
				.retrieve().body(String.class);
	}

}
