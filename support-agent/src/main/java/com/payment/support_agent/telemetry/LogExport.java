package com.payment.support_agent.telemetry;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

/** Connects the logs to OpenTelemetry. Spring Boot does this for metrics and traces, but not for logs. */
@Component
public class LogExport implements InitializingBean {

	private final OpenTelemetry openTelemetry;

	public LogExport(OpenTelemetry openTelemetry) {
		this.openTelemetry = openTelemetry;
	}

	@Override
	public void afterPropertiesSet() {
		OpenTelemetryAppender.install(openTelemetry);
	}

}
