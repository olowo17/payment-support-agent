package com.payment.agent_ai.exception;

import com.payment.agent_ai.model.PaymentStatus;

public class PaymentNotRefundableException extends RuntimeException {

        public PaymentNotRefundableException(PaymentStatus status) {
                super("Only a SUCCEEDED payment can be refunded, this one is " + status);
        }

}