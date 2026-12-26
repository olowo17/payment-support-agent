package com.payment.agent_ai.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.ObjectMappers;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.anthropic.services.blocking.beta.MessageService;
import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.exception.RefundClaimConflictException;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.model.Recommendation;
import com.payment.agent_ai.model.RefundClaim;
import com.payment.agent_ai.model.RefundClaimStatus;
import com.payment.agent_ai.repository.RefundClaimRepository;
import com.payment.agent_ai.service.PaymentService;
import com.payment.agent_ai.service.RefundClaimService;
import com.payment.agent_ai.support.ClaimReviewer.Review;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@Import(TestContainersConfiguration.class)
class ClaimReviewerTest {

	private static final BigDecimal THIRTY_FIVE = new BigDecimal("35.00");

	@MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
	private AnthropicClient claude;

	@Autowired
	private PaymentService paymentService;

	@Autowired
	private RefundClaimService refundClaimService;

	@Autowired
	private RefundClaimRepository refundClaimRepository;

	@Autowired
	private ClaimReviewer claimReviewer;

	private final MessageService messages = mock(MessageService.class);

	private UUID firstPaymentId;
	private UUID claimId;

	@BeforeEach
	void claimForADoubleCharge() {
		when(claude.beta().messages()).thenReturn(messages);
		String customerId = "customer-" + UUID.randomUUID();
		firstPaymentId = pay(customerId);
		claimId = refundClaimService.claim(customerId, pay(customerId), THIRTY_FIVE, "Charged twice").getId();
	}

	@Test
	void savesTheAdviceButLeavesTheDecisionToAPerson() throws Exception {
		StructuredMessage<Review> approve = reply("end_turn");
		when(messages.create(anyRequest())).thenReturn(approve);

		RefundClaim claim = claimReviewer.review(claimId);

		assertThat(claim.getRecommendation()).isEqualTo(Recommendation.APPROVE);
		assertThat(claim.getRecommendationReason()).isEqualTo("Paid twice.");
		assertThat(claim.getStatus()).isEqualTo(RefundClaimStatus.PENDING);
	}

	@Test
	void givesClaudeTheOtherPaymentForTheOrder() throws Exception {
		StructuredMessage<Review> approve = reply("end_turn");
		when(messages.create(anyRequest())).thenReturn(approve);

		claimReviewer.review(claimId);

		ArgumentCaptor<StructuredMessageCreateParams<Review>> request = ArgumentCaptor.captor();
		verify(messages).create(request.capture());
		assertThat(request.getValue().rawParams().messages().toString()).contains(firstPaymentId.toString());
	}

	@Test
	void aDecisionMadeDuringTheReviewStands() throws Exception {
		StructuredMessage<Review> approve = reply("end_turn");
		when(messages.create(anyRequest())).thenAnswer(call -> {
			refundClaimService.reject(claimId, "staff-1");
			return approve;
		});

		assertThatThrownBy(() -> claimReviewer.review(claimId)).isInstanceOf(RefundClaimConflictException.class);
		assertThat(refundClaimRepository.findById(claimId).orElseThrow().getStatus())
				.isEqualTo(RefundClaimStatus.REJECTED);
	}

	@Test
	void isUnsureWhenClaudeGivesNoUsableAnswer() throws Exception {
		StructuredMessage<Review> refusal = reply("refusal");
		when(messages.create(anyRequest())).thenReturn(refusal);

		assertThat(claimReviewer.review(claimId).getRecommendation()).isEqualTo(Recommendation.UNSURE);
	}

	private UUID pay(String customerId) {
		return paymentService.createPayment(customerId, "order-1", THIRTY_FIVE, "GBP", PaymentStatus.SUCCEEDED,
				"Payment accepted").getId();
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
