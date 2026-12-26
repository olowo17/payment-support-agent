package com.payment.support_agent.support;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.common.McpTransportContext;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

@Configuration
public class McpConfig {

	/** Everyone shares this connection, but each call carries the login of the customer who is asking. */
	@Bean
	McpSyncClient paymentMcpClient(@Value("${payment-service.url}") String url, HttpServletRequest currentRequest) {
		return McpClient.sync(HttpClientStreamableHttpTransport.builder(url)
						.httpRequestCustomizer((request, method, uri, body, context) ->
								request.setHeader(HttpHeaders.AUTHORIZATION, (String) context.get("login")))
						.build())
				// Read for every call, before the library moves to another thread
				.transportContextProvider(() -> McpTransportContext.create(
						Map.of("login", currentRequest.getHeader(HttpHeaders.AUTHORIZATION))))
				.build();
	}

}
