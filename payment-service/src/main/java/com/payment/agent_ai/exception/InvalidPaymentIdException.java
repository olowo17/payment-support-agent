package com.payment.agent_ai.exception;

public class InvalidPaymentIdException extends RuntimeException {

	public InvalidPaymentIdException() {
		super("That isn't a paymentId. Use the paymentId from find_payments, not an order reference");
	}

}
