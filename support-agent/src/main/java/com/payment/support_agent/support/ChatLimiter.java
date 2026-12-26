package com.payment.support_agent.support;

import com.payment.support_agent.exception.ChatLimitException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChatLimiter {

	static final int MESSAGES_PER_HOUR = 20;

	private final JdbcClient jdbcClient;

	/** Counts one message. Checking and counting are a single statement, so messages sent at once can't slip past. */
	public void countMessage(String customerId) {
		int counted = jdbcClient.sql("""
				INSERT INTO chat_usage (customer_id, hour, messages)
				VALUES (:customerId, date_trunc('hour', now()), 1)
				ON CONFLICT (customer_id, hour) DO UPDATE SET messages = chat_usage.messages + 1
				WHERE chat_usage.messages < :limit
				""")
				.param("customerId", customerId)
				.param("limit", MESSAGES_PER_HOUR)
				.update();
		if (counted == 0) {
			throw new ChatLimitException();
		}
	}

}
