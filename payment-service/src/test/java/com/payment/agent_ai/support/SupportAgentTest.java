package com.payment.agent_ai.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.ObjectMappers;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.services.blocking.beta.MessageService;
import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.model.ChatTurn;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.service.PaymentService;
import java.math.BigDecimal;
import java.util.List;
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
class SupportAgentTest {

	@MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
	private AnthropicClient claude;

	@Autowired
	private PaymentService paymentService;

	@Autowired
	private SupportAgent supportAgent;

	private final MessageService messages = mock(MessageService.class);

	@BeforeEach
	void useStandInForClaude() {
		when(claude.beta().messages()).thenReturn(messages);
	}

	@Test
	void runsTheToolClaudeAsksForThenReturnsItsAnswer() throws Exception {
		String customerId = "customer-" + UUID.randomUUID();
		paymentService.createPayment(customerId, "order-1", new BigDecimal("50.00"), "GBP",
				PaymentStatus.FAILED, "Card declined");
		BetaMessage asksForPayments = reply("tool_use", """
				{"type": "tool_use", "id": "tool-1", "name": "find_payments", "input": {"orderReference": null}}""");
		BetaMessage answers = reply("end_turn", """
				{"type": "text", "text": "Your payment failed."}""");
		when(messages.create(any(MessageCreateParams.class))).thenReturn(asksForPayments, answers);

		String answer = supportAgent.answer(customerId, List.of(), "What happened to my payment?");

		assertThat(answer).isEqualTo("Your payment failed.");
		ArgumentCaptor<MessageCreateParams> requests = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(messages, times(2)).create(requests.capture());
		assertThat(requests.getAllValues().getLast().messages().getLast().toString()).contains("order-1", "FAILED");
	}

	@Test
	void givesUpIfClaudeNeverStopsAskingForTools() throws Exception {
		BetaMessage asksForPayments = reply("tool_use", """
				{"type": "tool_use", "id": "tool-1", "name": "find_payments", "input": {"orderReference": null}}""");
		when(messages.create(any(MessageCreateParams.class))).thenReturn(asksForPayments);

		assertThat(supportAgent.answer("customer-1", List.of(), "Hello")).startsWith("Sorry, I couldn't answer that");
		verify(messages, times(6)).create(any(MessageCreateParams.class));
	}

	@Test
	void sendsClaudeTheEarlierMessages() throws Exception {
		BetaMessage answers = reply("end_turn", """
				{"type": "text", "text": "Thanks, looking at order-1004."}""");
		when(messages.create(any(MessageCreateParams.class))).thenReturn(answers);
		ChatTurn earlier = new ChatTurn(UUID.randomUUID(), "customer-1", "I want a refund", "Which order is it for?");

		supportAgent.answer("customer-1", List.of(earlier), "order-1004");

		ArgumentCaptor<MessageCreateParams> request = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(messages).create(request.capture());
		assertThat(request.getValue().messages().toString())
				.containsSubsequence("I want a refund", "Which order is it for?", "order-1004");
	}

	private BetaMessage reply(String stopReason, String content) throws Exception {
		return ObjectMappers.jsonMapper().readValue("""
				{"id": "msg-1", "type": "message", "role": "assistant", "model": "claude-opus-5-6",
				 "stop_reason": "%s", "usage": {"input_tokens": 1, "output_tokens": 1}, "content": [%s]}
				""".formatted(stopReason, content), BetaMessage.class);
	}

}
