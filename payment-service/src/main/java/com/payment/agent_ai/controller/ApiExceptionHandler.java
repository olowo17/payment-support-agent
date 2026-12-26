package com.payment.agent_ai.controller;

import com.anthropic.errors.AnthropicException;
import com.payment.agent_ai.exception.ChatLimitException;
import com.payment.agent_ai.exception.ConversationNotFoundException;
import com.payment.agent_ai.exception.IdempotencyConflictException;
import com.payment.agent_ai.exception.PaymentNotFoundException;
import com.payment.agent_ai.exception.PaymentNotRefundableException;
import com.payment.agent_ai.exception.RefundClaimConflictException;
import com.payment.agent_ai.exception.RefundClaimNotFoundException;
import com.payment.agent_ai.exception.RefundExceedsPaymentException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

        @ExceptionHandler
        ProblemDetail handle(PaymentNotFoundException e) {
                return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        }

        @ExceptionHandler
        ProblemDetail handle(IdempotencyConflictException e) {
                return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        }

        @ExceptionHandler
        ProblemDetail handle(RefundExceedsPaymentException e) {
                return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
        }

        @ExceptionHandler
        ProblemDetail handle(DataIntegrityViolationException e) {
                if (!e.getMostSpecificCause().getMessage().contains("refunds_idempotency_key_key")) {
                        throw e;
                }
                return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Idempotency key was already used for a different refund");
        }

        @ExceptionHandler
        ProblemDetail handle(PaymentNotRefundableException e) {
                return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
        }

        @ExceptionHandler
        ProblemDetail handle(AnthropicException e) {
                log.error("Claude call failed", e);
                return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "The support assistant is unavailable right now");
        }

	@ExceptionHandler
	ProblemDetail handle(RefundClaimNotFoundException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(RefundClaimConflictException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(ConversationNotFoundException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(ChatLimitException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
	}

}
