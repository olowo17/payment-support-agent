package com.payment.support_agent.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.anthropic.core.JsonValue;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Uses a stand-in for payment-service, so nothing else needs to be running. */
class SupportToolsTest {

	private static final String URL = "http://payment-service";
	private static final UUID PAYMENT_ID = UUID.randomUUID();

	private MockRestServiceServer paymentService;
	private SupportTools supportTools;

	@BeforeEach
	void logInAsDan() {
		RestClient.Builder builder = RestClient.builder();
		paymentService = MockRestServiceServer.bindTo(builder).build();
		MockHttpServletRequest currentRequest = new MockHttpServletRequest();
		currentRequest.addHeader("Authorization", "Basic dans-login");
		supportTools = new SupportTools(new PaymentClient(builder, URL, currentRequest));
	}

	@Test
	void passesTheLoginOnAndReturnsThePayments() {
		paymentService.expect(requestTo(URL + "/payments?orderReference=order-1"))
				.andExpect(header("Authorization", "Basic dans-login"))
				.andRespond(withSuccess("[{\"status\": \"FAILED\"}]", MediaType.APPLICATION_JSON));

		assertThat(textOf(run("find_payments", Map.of("orderReference", "order-1")))).contains("FAILED");
	}

	@Test
	void requestRefundSendsAClaim() {
		paymentService.expect(requestTo(URL + "/payments/" + PAYMENT_ID + "/refund-claims"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(content().json("{\"amount\": 35.00, \"reason\": \"Charged twice\"}"))
				.andRespond(withSuccess("{\"status\": \"PENDING\"}", MediaType.APPLICATION_JSON));

		assertThat(textOf(run("request_refund",
				Map.of("paymentId", PAYMENT_ID, "amount", 35.00, "reason", "Charged twice")))).contains("PENDING");
	}

	@Test
	void tellsClaudeWhyPaymentServiceSaidNo() {
		paymentService.expect(requestTo(URL + "/payments/" + PAYMENT_ID + "/timeline"))
				.andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_PROBLEM_JSON)
						.body("{\"status\": 404, \"detail\": \"Payment not found\"}"));

		BetaToolResultBlockParam result = run("get_timeline", Map.of("paymentId", PAYMENT_ID));

		assertThat(result.isError()).contains(true);
		assertThat(textOf(result)).isEqualTo("Payment not found");
	}

	@Test
	void anOrderReferenceAsPaymentIdIsAnErrorClaudeCanRead() {
		BetaToolResultBlockParam result = run("get_timeline", Map.of("paymentId", "order-1004"));

		assertThat(result.isError()).contains(true);
		assertThat(textOf(result)).contains("find_payments");
	}

	@Test
	void doesNotTellClaudeWhenPaymentServiceIsBroken() {
		paymentService.expect(requestTo(URL + "/payments/" + PAYMENT_ID + "/timeline")).andRespond(withServerError());

		assertThatThrownBy(() -> run("get_timeline", Map.of("paymentId", PAYMENT_ID)))
				.isInstanceOf(RestClientException.class);
	}

	private BetaToolResultBlockParam run(String tool, Map<String, ?> input) {
		return supportTools.run(BetaToolUseBlock.builder().id("tool-use-1").name(tool).input(JsonValue.from(input)).build());
	}

	private String textOf(BetaToolResultBlockParam result) {
		return result.content().orElseThrow().asString();
	}

}
