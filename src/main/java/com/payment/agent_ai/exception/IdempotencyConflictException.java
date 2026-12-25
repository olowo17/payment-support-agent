package com.payment.agent_ai.exception;

public class IdempotencyConflictException extends RuntimeException {

        public IdempotencyConflictException(String idempotencyKey) {
                super("Idempotency key was already used for a different refund: " + idempotencyKey);
        }

}