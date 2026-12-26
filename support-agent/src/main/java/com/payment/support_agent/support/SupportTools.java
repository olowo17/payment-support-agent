package com.payment.support_agent.support;

import com.anthropic.errors.AnthropicException;
import com.anthropic.helpers.McpBetaTool;
import com.anthropic.mcp.BetaMcp;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.payment.support_agent.exception.PaymentServiceException;
import io.modelcontextprotocol.client.McpSyncClient;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** The tools payment-service offers over MCP. */
@Component
@RequiredArgsConstructor
public class SupportTools {

	private final McpSyncClient paymentMcpClient;
	private final JsonMapper jsonMapper;

	/** Asks payment-service for its tools. Their names and descriptions are written there. */
	public List<McpBetaTool> list() {
		try {
			return BetaMcp.mcpTools(paymentMcpClient.listTools().tools(), paymentMcpClient);
		} catch (RuntimeException e) {
			throw new PaymentServiceException(e);
		}
	}

	/** Runs one tool in payment-service, which gets the customer from the login, never from Claude. */
	public BetaToolResultBlockParam run(List<McpBetaTool> tools, BetaToolUseBlock toolUse) {
		BetaToolResultBlockParam.Builder result = BetaToolResultBlockParam.builder().toolUseId(toolUse.id());
		try {
			McpBetaTool tool = tools.stream()
					.filter(candidate -> candidate.name().equals(toolUse.name()))
					.findFirst()
					.orElseThrow(() -> new AnthropicException("Unknown tool: " + toolUse.name()));
			String input = jsonMapper.writeValueAsString(toolUse._input().convert(Map.class));
			return result.content(tool.runner().apply(input)).build();
		} catch (AnthropicException e) {
			// The tool said no, for example "Payment not found", and Claude can use that
			return result.content(e.getMessage()).isError(true).build();
		} catch (RuntimeException e) {
			throw new PaymentServiceException(e);
		}
	}

}
