package com.payment.agent_ai.exception;

import java.math.BigDecimal;

public class RefundExceedsPaymentException extends RuntimeException {

        public RefundExceedsPaymentException(BigDecimal requested, BigDecimal remaining) {
                super("Cannot refund " + requested + ", only " + remaining + " is left to refund");
        }

}