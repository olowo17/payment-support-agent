package com.payment.agent_ai.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.core.JsonValue;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.service.PaymentQueryService;
import com.payment.agent_ai.service.PaymentService;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestContainersConfiguration.class)
class SupportToolsTest {

        @Autowired
        private PaymentService paymentService;

        @Autowired
        private PaymentQueryService paymentQueryService;

        @Autowired
        private SupportTools supportTools;

        private String customerId;
        private String paymentId;

        @BeforeEach
        void createFailedPayment() {
                customerId = "customer-" + UUID.randomUUID();
                paymentId = paymentService.createPayment(customerId, "order-1", new BigDecimal("50.00"), "GBP",
                                PaymentStatus.FAILED, "Card declined").getId().toString();
        }

        @Test
        void findPaymentsReturnsTheCustomersPayments() {
                BetaToolResultBlockParam result = supportTools.run(customerId,
                                toolUse("find_payments", Map.of("orderReference", "order-1")));

                assertThat(textOf(result)).contains(paymentId, "FAILED");
        }

        @Test
        void getTimelineSaysWhyAPaymentFailed() {
                BetaToolResultBlockParam result = supportTools.run(customerId,
                                toolUse("get_timeline", Map.of("paymentId", paymentId)));

                assertThat(textOf(result)).contains("Card declined");
        }

        @Test
        void anotherCustomersPaymentIsAnErrorClaudeCanRead() {
                BetaToolResultBlockParam result = supportTools.run("someone-else",
                                toolUse("get_timeline", Map.of("paymentId", paymentId)));

                assertThat(result.isError()).contains(true);
                assertThat(textOf(result)).contains("Payment not found");
        }

        @Test
        void requestRefundOnlyCreatesAClaimAndMovesNoMoney() {
                UUID paid = paymentService.createPayment(customerId, "order-2", new BigDecimal("35.00"), "GBP",
                                PaymentStatus.SUCCEEDED, "Payment accepted").getId();

                BetaToolResultBlockParam result = supportTools.run(customerId, toolUse("request_refund",
                                Map.of("paymentId", paid.toString(), "amount", 35.00, "reason", "Charged twice")));

                assertThat(textOf(result)).contains("PENDING");
                assertThat(paymentQueryService.findPayments(customerId, "order-2").getFirst().refunded())
                                .isEqualByComparingTo("0");
        }

        @Test
        void requestRefundRefusesAnAmountThatMakesNoSense() {
                BetaToolResultBlockParam result = supportTools.run(customerId, toolUse("request_refund",
                                Map.of("paymentId", paymentId, "amount", -5, "reason", "Charged twice")));

                assertThat(result.isError()).contains(true);
                assertThat(textOf(result)).contains("amount");
        }

        @Test
        void anOrderReferenceAsPaymentIdIsAnErrorClaudeCanRead() {
                BetaToolResultBlockParam result = supportTools.run(customerId,
                        toolUse("get_timeline", Map.of("paymentId", "order-1004")));

                assertThat(result.isError()).contains(true);
                assertThat(textOf(result)).contains("find_payments");
        }

        private BetaToolUseBlock toolUse(String name, Map<String, ?> input) {
                return BetaToolUseBlock.builder().id("tool-use-1").name(name).input(JsonValue.from(input)).build();
        }

        private String textOf(BetaToolResultBlockParam result) {
                return result.content().orElseThrow().asString();
        }

}