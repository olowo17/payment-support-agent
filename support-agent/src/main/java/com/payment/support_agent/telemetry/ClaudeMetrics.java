package com.payment.support_agent.telemetry;

import com.anthropic.models.beta.messages.BetaUsage;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.util.function.Function;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Measures our calls to Claude and its tools. It never records what anyone said. */
@Component
@RequiredArgsConstructor
public class ClaudeMetrics {

	private final ObservationRegistry observationRegistry;
	private final MeterRegistry meterRegistry;

	/** Times one call to Claude and counts its tokens. The purpose is what we asked for: "chat" or "review". */
	public <T> T measureCall(String purpose, Supplier<T> call, Function<T, BetaUsage> usageOf) {
		T reply = Observation.createNotStarted("claude.call", observationRegistry)
				.lowCardinalityKeyValue("purpose", purpose)
				.observe(call);
		BetaUsage usage = usageOf.apply(reply);
		meterRegistry.counter("claude.tokens", "purpose", purpose, "type", "input").increment(usage.inputTokens());
		meterRegistry.counter("claude.tokens", "purpose", purpose, "type", "output").increment(usage.outputTokens());
		return reply;
	}

	/** Times one tool. */
	public <T> T measureTool(String name, Supplier<T> tool) {
		return Observation.createNotStarted("claude.tool", observationRegistry)
				.lowCardinalityKeyValue("tool", name)
				.observe(tool);
	}

}
