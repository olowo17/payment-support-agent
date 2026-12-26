package com.payment.support_agent.support;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClaudeConfig {

	/** Finds your sign-in by itself: ANTHROPIC_API_KEY if it is set, otherwise your "ant auth login" profile. */
	@Bean
	AnthropicClient anthropicClient() {
		return AnthropicOkHttpClient.fromEnv();
	}

}
