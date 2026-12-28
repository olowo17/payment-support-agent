package com.payment.support_agent.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.ObjectMappers;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.anthropic.services.blocking.beta.MessageService;
import com.payment.support_agent.telemetry.ClaudeMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import com.payment.support_agent.model.Recommendation;
import com.payment.support_agent.support.ClaimReviewer.Review;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;

class ClaimReviewerTest {

	private static final UUID CLAIM_ID = UUID.randomUUID();

	private final AnthropicClient claude = mock(AnthropicClient.class, Answers.RETURNS_DEEP_STUBS);
	private final MessageService messages = mock(MessageService.class);
	private final PaymentClient paymentClient = mock(PaymentClient.class);
	private final ClaimReviewer claimReviewer = new ClaimReviewer(claude, paymentClient,
			new ClaudeMetrics(ObservationRegistry.NOOP, new SimpleMeterRegistry()));

	@BeforeEach
	void useStandIns() {
		when(claude.beta().messages()).thenReturn(messages);
		when(paymentClient.getClaimFacts(CLAIM_ID)).thenReturn("the facts");
	}

	@Test
	void givesClaudeTheFactsAndSavesItsAdvice() throws Exception {
		StructuredMessage<Review> approve = reply("end_turn");
		when(messages.create(anyRequest())).thenReturn(approve);

		claimReviewer.review(CLAIM_ID);

		ArgumentCaptor<StructuredMessageCreateParams<Review>> request = ArgumentCaptor.captor();
		verify(messages).create(request.capture());
		assertThat(request.getValue().rawParams().messages().toString()).contains("the facts");
		verify(paymentClient).recommend(CLAIM_ID, Recommendation.APPROVE, "Paid twice.");
	}

	@Test
	void isUnsureWhenClaudeGivesNoUsableAnswer() throws Exception {
		StructuredMessage<Review> refusal = reply("refusal");
		when(messages.create(anyRequest())).thenReturn(refusal);

		claimReviewer.review(CLAIM_ID);

		verify(paymentClient).recommend(eq(CLAIM_ID), eq(Recommendation.UNSURE), any());
	}

	private StructuredMessageCreateParams<Review> anyRequest() {
		return any();
	}

	private StructuredMessage<Review> reply(String stopReason) throws Exception {
		return new StructuredMessage<>(Review.class, ObjectMappers.jsonMapper().readValue("""
				{"id": "msg-1", "type": "message", "role": "assistant", "model": "claude-opus-5-6",
				 "stop_reason": "%s", "usage": {"input_tokens": 1, "output_tokens": 1},
				 "content": [{"type": "text", "text": "{\\"recommendation\\": \\"APPROVE\\", \\"reason\\": \\"Paid twice.\\"}"}]}
				""".formatted(stopReason), BetaMessage.class));
	}

}
