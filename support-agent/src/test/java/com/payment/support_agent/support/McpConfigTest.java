package com.payment.support_agent.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import io.modelcontextprotocol.client.McpSyncClient;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class McpConfigTest {

	private final List<String> logins = new CopyOnWriteArrayList<>();
	private HttpServer paymentService;

	/** It answers every call with an error, because only the login it was sent matters here. */
	@BeforeEach
	void startStandInForPaymentService() throws Exception {
		paymentService = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		paymentService.createContext("/mcp", exchange -> {
			logins.add(exchange.getRequestHeaders().getFirst("Authorization"));
			exchange.sendResponseHeaders(500, -1);
			exchange.close();
		});
		paymentService.start();
	}

	@AfterEach
	void stopStandIn() {
		paymentService.stop(0);
	}

	@Test
	void eachCallUsesTheLoginOfWhoeverIsAsking() {
		MockHttpServletRequest currentRequest = new MockHttpServletRequest();
		String url = "http://localhost:" + paymentService.getAddress().getPort();

		try (McpSyncClient client = new McpConfig().paymentMcpClient(url, currentRequest,
				Tracer.NOOP, Propagator.NOOP)) {
			currentRequest.addHeader("Authorization", "Basic dans-login");
			assertThatThrownBy(client::listTools);
			assertThat(logins).isNotEmpty().containsOnly("Basic dans-login");

			logins.clear();
			currentRequest.removeHeader("Authorization");
			currentRequest.addHeader("Authorization", "Basic alices-login");
			assertThatThrownBy(client::listTools);
			assertThat(logins).isNotEmpty().containsOnly("Basic alices-login");
		}
	}

}
