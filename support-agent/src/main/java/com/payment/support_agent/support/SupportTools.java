package com.payment.support_agent.support;

import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

@Component
@RequiredArgsConstructor
public class SupportTools {

	@JsonClassDescription("""
			Lists the current customer's payments, newest first, with the status, the amount paid, \
			how much was refunded and how much can still be refunded.""")
	public record FindPayments(
			@JsonPropertyDescription("Only return payments for this order, such as order-1042. Use null to get all of them.")
			Optional<String> orderReference) {
	}

	@JsonClassDescription("""
			Lists everything that happened to one payment, oldest first, including why a payment failed \
			or a refund was refused. Get the paymentId from find_payments.""")
	public record GetTimeline(
			@JsonPropertyDescription("The paymentId from find_payments")
			UUID paymentId) {
	}

	@JsonClassDescription("""
			Asks the support team to refund one payment. This moves no money: a person decides later. \
			Use it only when the customer has asked for a refund.""")
	public record RequestRefund(
			@JsonPropertyDescription("The paymentId from find_payments")
			UUID paymentId,
			@JsonPropertyDescription("How much to refund, such as 20.00. It can't be more than the refundable amount.")
			BigDecimal amount,
			@JsonPropertyDescription("Why the customer wants the refund, in one short sentence")
			String reason) {
	}

	private final PaymentClient paymentClient;

	/** Runs one tool. payment-service gets the customer from the login, never from Claude. */
	public BetaToolResultBlockParam run(BetaToolUseBlock toolUse) {
		BetaToolResultBlockParam.Builder result = BetaToolResultBlockParam.builder().toolUseId(toolUse.id());
		try {
			String answer = switch (toolUse.name()) {
				case "find_payments" -> findPayments(toolUse.input(FindPayments.class));
				case "get_timeline" -> paymentClient.getTimeline(toolUse.input(GetTimeline.class).paymentId());
				case "request_refund" -> requestRefund(toolUse.input(RequestRefund.class));
				default -> throw new IllegalArgumentException("Unknown tool: " + toolUse.name());
			};
			return result.content(answer).build();
		} catch (AnthropicInvalidDataException e) {
			return result.content("That input isn't valid. A paymentId is a UUID from find_payments, not an order reference, "
					+ "and an amount is a number.")
					.isError(true).build();
		} catch (HttpClientErrorException.BadRequest | HttpClientErrorException.NotFound
				| HttpClientErrorException.Conflict | HttpClientErrorException.UnprocessableContent e) {
			// payment-service explains the problem in "detail", and Claude can use that
			return result.content(String.valueOf(e.getResponseBodyAs(ProblemDetail.class).getDetail()))
					.isError(true).build();
		} catch (IllegalArgumentException e) {
			return result.content(e.getMessage()).isError(true).build();
		}
	}

	private String findPayments(FindPayments input) {
		return input.orderReference()
				.map(paymentClient::findPayments)
				.orElseGet(paymentClient::findPayments);
	}

	private String requestRefund(RequestRefund input) {
		return paymentClient.requestRefund(input.paymentId(), input.amount(), input.reason());
	}

}
