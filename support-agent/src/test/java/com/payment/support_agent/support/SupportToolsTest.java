package com.payment.support_agent.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anthropic.core.JsonValue;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.payment.support_agent.exception.PaymentServiceException;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.JsonSchema;
import io.modelcontextprotocol.spec.McpSchema.ListToolsResult;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class SupportToolsTest {

	private final McpSyncClient client = mock(McpSyncClient.class);
	private final SupportTools supportTools = new SupportTools(client, JsonMapper.shared());

	@BeforeEach
	void paymentServiceOffersOneTool() {
		Tool findPayments = Tool.builder().name("find_payments").description("Lists the payments")
				.inputSchema(new JsonSchema("object", Map.of(), List.of(), null, null, null)).build();
		when(client.listTools()).thenReturn(new ListToolsResult(List.of(findPayments), null));
	}

	@Test
	void runsTheToolInPaymentService() {
		when(client.callTool(any())).thenReturn(answer("the payments", false));

		assertThat(run("find_payments").toString()).contains("the payments");
		verify(client).callTool(new CallToolRequest("find_payments", Map.of("orderReference", "order-1")));
	}

	@Test
	void tellsClaudeWhyAToolSaidNo() {
		when(client.callTool(any())).thenReturn(answer("Payment not found", true));

		BetaToolResultBlockParam result = run("find_payments");

		assertThat(result.isError()).contains(true);
		assertThat(result.content().orElseThrow().asString()).isEqualTo("Payment not found");
	}

	@Test
	void anUnknownToolIsAnErrorClaudeCanRead() {
		assertThat(run("delete_everything").isError()).contains(true);
	}

	@Test
	void stopsWhenPaymentServiceIsBroken() {
		when(client.callTool(any())).thenThrow(new IllegalStateException("Connection lost"));

		assertThatThrownBy(() -> run("find_payments")).isInstanceOf(PaymentServiceException.class);
	}

	private BetaToolResultBlockParam run(String tool) {
		return supportTools.run(supportTools.list(), BetaToolUseBlock.builder().id("tool-use-1").name(tool)
				.input(JsonValue.from(Map.of("orderReference", "order-1"))).build());
	}

	private CallToolResult answer(String text, boolean isError) {
		return CallToolResult.builder().addTextContent(text).isError(isError).build();
	}

}
