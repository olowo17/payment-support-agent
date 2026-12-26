package com.payment.support_agent.exception;

import java.util.UUID;

public class ConversationNotFoundException extends RuntimeException {

	public ConversationNotFoundException(UUID conversationId) {
		super("Conversation not found: " + conversationId);
	}

}
