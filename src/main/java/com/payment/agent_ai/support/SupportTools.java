package com.payment.agent_ai.support;

import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.payment.agent_ai.exception.PaymentNotFoundException;
import com.payment.agent_ai.service.PaymentQueryService;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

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

        private final PaymentQueryService paymentQueryService;
        private final JsonMapper jsonMapper;

        /** Runs one tool. The customer comes from us, never from Claude. */
        public BetaToolResultBlockParam run(String customerId, BetaToolUseBlock toolUse) {
                BetaToolResultBlockParam.Builder result = BetaToolResultBlockParam.builder().toolUseId(toolUse.id());
                try {
                        Object answer = switch (toolUse.name()) {
                                case "find_payments" -> findPayments(customerId, Objects.requireNonNull(toolUse.input(FindPayments.class)));
                                case "get_timeline" -> paymentQueryService.getTimeline(customerId, toolUse.input(GetTimeline.class).paymentId());
                                default -> throw new IllegalArgumentException("Unknown tool: " + toolUse.name());
                        };
                        return result.content(jsonMapper.writeValueAsString(answer)).build();
                } catch (PaymentNotFoundException | IllegalArgumentException e) {
                        return result.content(e.getMessage()).isError(true).build();
                }
        }

        private Object findPayments(String customerId, FindPayments input) {
                return input.orderReference()
                                .map(order -> paymentQueryService.findPayments(customerId, order))
                                .orElseGet(() -> paymentQueryService.findPayments(customerId));
        }

}