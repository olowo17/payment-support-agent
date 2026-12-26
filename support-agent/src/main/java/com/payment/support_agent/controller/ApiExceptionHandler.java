package com.payment.support_agent.controller;

import com.anthropic.errors.AnthropicException;
import com.payment.support_agent.exception.ChatLimitException;
import com.payment.support_agent.exception.ConversationNotFoundException;
import com.payment.support_agent.exception.PaymentServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler
	ProblemDetail handle(ConversationNotFoundException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(ChatLimitException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handle(AnthropicException e) {
		log.error("Claude call failed", e);
		return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "The support assistant is unavailable right now");
	}

	/** payment-service said no, for example because the claim was already decided. Pass its answer on. */
	@ExceptionHandler
	ProblemDetail handle(HttpClientErrorException e) {
		return e.getResponseBodyAs(ProblemDetail.class);
	}

	/** payment-service is down or broken. */
	@ExceptionHandler({RestClientException.class, PaymentServiceException.class})
	ProblemDetail handle(RuntimeException e) {
		log.error("payment-service call failed", e);
		return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "The payment service is unavailable right now");
	}

}
