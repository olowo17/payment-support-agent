package com.payment.support_agent.exception;

public class PaymentServiceException extends RuntimeException {

	public PaymentServiceException(Throwable cause) {
		super("payment-service is unavailable", cause);
	}

}
