package com.payment.support_agent.support;

import com.anthropic.client.AnthropicClient;
import com.anthropic.helpers.McpBetaTool;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaTextBlock;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.payment.support_agent.model.ChatTurn;
import com.payment.support_agent.telemetry.ClaudeMetrics;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportAgent {

	private static final int MAX_ROUNDS = 6;

	private static final String NO_ANSWER = "Sorry, I couldn't answer that. Please contact our support team.";

	private static final String INSTRUCTIONS = """
			You are a payment support assistant, helping one customer with their own payments.

			- Use the tools to look up the facts before you answer a question about a payment.
			- Only state what the tools return. If they don't explain something, say you don't know why it happened.
			- When the customer asks for a refund, look up the payment first, then use request_refund. If they haven't \
			made clear which payment or how much, ask them first, even if you think you know.
			- If one order was paid for twice and the customer wants the extra payment back, choose the newer one.
			- A person on the support team decides every refund. Say the request has been sent for review. Never say \
			or suggest that a refund is approved, paid or certain unless the tools show it was paid.
			- A PENDING payment is still being processed. It has not failed.
			- Reply in a few short, friendly sentences of plain text. Refer to orders by their order reference, \
			and leave out payment IDs and internal names such as SUCCEEDED.
			""";

	private final AnthropicClient claude;
	private final SupportTools supportTools;
	private final ClaudeMetrics claudeMetrics;

	public String answer(List<ChatTurn> history, String question) {
		List<McpBetaTool> tools = supportTools.list();
		MessageCreateParams.Builder conversation = MessageCreateParams.builder()
				.model("claude-opus-5-6")
				.maxTokens(16000L)
				.outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM).build())
				.addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
				.fallbacksDefault()
				.system(INSTRUCTIONS)
				.addTools(tools);

		history.forEach(turn -> conversation.addUserMessage(turn.getQuestion()).addAssistantMessage(turn.getAnswer()));
		conversation.addUserMessage(question);

		for (int round = 1; round <= MAX_ROUNDS; round++) {
			BetaMessage reply = claudeMetrics.measureCall("chat",
					() -> claude.beta().messages().create(conversation.build()), BetaMessage::usage);
			BetaStopReason stopReason = reply.stopReason().orElse(null);
			log.info("Round {}: {}, {} tokens in, {} tokens out", round, stopReason,
					reply.usage().inputTokens(), reply.usage().outputTokens());

			if (BetaStopReason.END_TURN.equals(stopReason)) {
				String text = textOf(reply);
				return text.isBlank() ? NO_ANSWER : text;
			}
			if (!BetaStopReason.TOOL_USE.equals(stopReason)) {
				return NO_ANSWER;
			}

			// Claude wants facts: keep its request in the conversation, then add our results
			conversation.addMessage(reply);
			conversation.addUserMessageOfContentBlockParams(runTools(tools, reply));
		}
		return NO_ANSWER;
	}

	private List<BetaContentBlockParam> runTools(List<McpBetaTool> tools, BetaMessage reply) {
		return reply.content().stream()
				.flatMap(block -> block.toolUse().stream())
				.peek(toolUse -> log.info("Claude asked for {}", toolUse.name()))
				.map(toolUse -> BetaContentBlockParam.ofToolResult(
						claudeMetrics.measureTool(toolUse.name(), () -> supportTools.run(tools, toolUse))))
				.toList();
	}

	private String textOf(BetaMessage reply) {
		return reply.content().stream()
				.flatMap(block -> block.text().stream())
				.map(BetaTextBlock::text)
				.collect(Collectors.joining("\n"));
	}

}
