package com.payment.support_agent.support;

import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.common.McpTransportContext;
import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

@Configuration
public class McpConfig {

	/** Added to one call to payment-service. */
	private record Headers(Map<String, String> values) {
	}

	/** Everyone shares this connection, but each call carries the login of the customer who is asking. */
	@Bean
	McpSyncClient paymentMcpClient(@Value("${payment-service.url}") String url, HttpServletRequest currentRequest,
			Tracer tracer, Propagator propagator) {
		return McpClient.sync(HttpClientStreamableHttpTransport.builder(url)
						.httpRequestCustomizer((request, method, uri, body, context) ->
								((Headers) context.get("headers")).values().forEach(request::setHeader))
						.build())
				// Read for every call, before the library moves to another thread
				.transportContextProvider(() -> McpTransportContext.create(
						Map.of("headers", headersFor(currentRequest, tracer, propagator))))
				.build();
	}

	private Headers headersFor(HttpServletRequest currentRequest, Tracer tracer, Propagator propagator) {
		Map<String, String> headers = new HashMap<>();
		headers.put(HttpHeaders.AUTHORIZATION, currentRequest.getHeader(HttpHeaders.AUTHORIZATION));
		// Lets Grafana follow one chat through both apps
		TraceContext trace = tracer.currentTraceContext().context();
		if (trace != null) {
			propagator.inject(trace, headers, Map::put);
		}
		return new Headers(headers);
	}

}
