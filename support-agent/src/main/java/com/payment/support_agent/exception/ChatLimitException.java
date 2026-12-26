package com.payment.support_agent.exception;

public class ChatLimitException extends RuntimeException {

	public ChatLimitException() {
		super("You've sent too many messages this hour. Please try again later.");
	}

}
