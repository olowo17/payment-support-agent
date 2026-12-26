package com.payment.agent_ai.model;

public enum PaymentEventType {
        PAYMENT_PENDING,
        PAYMENT_SUCCEEDED,
        PAYMENT_FAILED,
        REFUND_SUCCEEDED,
        REFUND_REFUSED,
	REFUND_CLAIMED,
	REFUND_REJECTED
}