package com.payment.agent_ai.mcp;

import com.payment.agent_ai.dto.PaymentSummary;
import com.payment.agent_ai.dto.RefundClaimResponse;
import com.payment.agent_ai.dto.TimelineEntry;
import com.payment.agent_ai.exception.InvalidPaymentIdException;
import com.payment.agent_ai.exception.PaymentNotFoundException;
import com.payment.agent_ai.exception.PaymentNotRefundableException;
import com.payment.agent_ai.exception.RefundClaimConflictException;
import com.payment.agent_ai.exception.RefundExceedsPaymentException;
import com.payment.agent_ai.service.PaymentQueryService;
import com.payment.agent_ai.service.RefundClaimService;
import jakarta.validation.ConstraintViolationException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** The tools other AI apps can use over MCP. None of them moves money. */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentMcpTools {

        private final PaymentQueryService paymentQueryService;
        private final RefundClaimService refundClaimService;

        @McpTool(name = "find_payments", annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false),
                        description = """
                                        Lists the current customer's payments, newest first, with the status, the amount paid, \
                                        how much was refunded and how much can still be refunded.""")
        public List<PaymentSummary> findPayments(
                        @McpToolParam(required = false, description = "Only return payments for this order, such as order-1042. Leave it out to get all of them.")
                        String orderReference) {
                return run(() -> orderReference == null
                                ? paymentQueryService.findPayments(customerId())
                                : paymentQueryService.findPayments(customerId(), orderReference));
        }

        @McpTool(name = "get_timeline", annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false),
                        description = """
                                        Lists everything that happened to one payment, oldest first, including why a payment failed \
                                        or a refund was refused. Get the paymentId from find_payments.""")
        public List<TimelineEntry> getTimeline(
                        @McpToolParam(description = "The paymentId from find_payments") String paymentId) {
                return run(() -> paymentQueryService.getTimeline(customerId(), toId(paymentId)));
        }

        @McpTool(name = "request_refund", annotations = @McpAnnotations(destructiveHint = false, openWorldHint = false),
                        description = """
                                        Asks the support team to refund one payment. This moves no money: a person decides later. \
                                        Use it only when the customer has asked for a refund.""")
        public RefundClaimResponse requestRefund(
                        @McpToolParam(description = "The paymentId from find_payments") String paymentId,
                        @McpToolParam(description = "How much to refund, such as 20.00. It can't be more than the refundable amount.") BigDecimal amount,
                        @McpToolParam(description = "Why the customer wants the refund, in one short sentence") String reason) {
                return run(() -> RefundClaimResponse.from(refundClaimService.claim(customerId(), toId(paymentId), amount, reason)));
        }

        /** The customer comes from the login, never from the AI. */
        private String customerId() {
                return SecurityContextHolder.getContext().getAuthentication().getName();
        }

        /** Takes the ID as text, so a wrong one gets our message and not a Java error. */
        private UUID toId(String paymentId) {
                try {
                        return UUID.fromString(paymentId);
                } catch (IllegalArgumentException e) {
                        throw new InvalidPaymentIdException();
                }
        }

        /** Error messages are sent to the AI, so only let through the ones we wrote for it. */
        private <T> T run(Supplier<T> tool) {
                try {
                        return tool.get();
                } catch (InvalidPaymentIdException | PaymentNotFoundException | PaymentNotRefundableException | RefundExceedsPaymentException
                                | RefundClaimConflictException | ConstraintViolationException e) {
                        throw e;
                } catch (RuntimeException e) {
                        log.error("MCP tool failed", e);
                        throw new IllegalStateException("Something went wrong. Please try again later.");
                }
        }

}