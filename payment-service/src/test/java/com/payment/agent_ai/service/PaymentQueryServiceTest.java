package com.payment.agent_ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.dto.PaymentSummary;
import com.payment.agent_ai.dto.TimelineEntry;
import com.payment.agent_ai.exception.PaymentNotFoundException;
import com.payment.agent_ai.model.PaymentEventType;
import com.payment.agent_ai.model.PaymentStatus;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestContainersConfiguration.class)
class PaymentQueryServiceTest {

        @Autowired
        private PaymentService paymentService;

        @Autowired
        private RefundService refundService;

        @Autowired
        private PaymentQueryService paymentQueryService;

        private String customerId;

        @BeforeEach
        void newCustomer() {
                customerId = "customer-" + UUID.randomUUID();
        }

        @Test
        void findsOnlyTheCustomersPaymentsNewestFirst() {
                UUID older = pay(customerId, "order-1", PaymentStatus.SUCCEEDED);
                UUID newer = pay(customerId, "order-2", PaymentStatus.SUCCEEDED);
                pay("someone-else", "order-1", PaymentStatus.SUCCEEDED);

                assertThat(paymentQueryService.findPayments(customerId))
                        .extracting(PaymentSummary::paymentId)
                        .containsExactly(newer, older);
        }

        @Test
        void findsEveryPaymentForAnOrder() {
                UUID first = pay(customerId, "order-1", PaymentStatus.SUCCEEDED);
                UUID chargedAgain = pay(customerId, "order-1", PaymentStatus.SUCCEEDED);
                pay(customerId, "order-2", PaymentStatus.SUCCEEDED);

                assertThat(paymentQueryService.findPayments(customerId, "order-1"))
                        .extracting(PaymentSummary::paymentId)
                        .containsExactly(chargedAgain, first);
        }

        @Test
        void showsHowMuchWasRefundedAndHowMuchIsLeft() {
                UUID paymentId = pay(customerId, "order-1", PaymentStatus.SUCCEEDED);
                refundService.refund(paymentId, UUID.randomUUID().toString(), new BigDecimal("20.00"));

                PaymentSummary summary = paymentQueryService.findPayments(customerId).getFirst();

                assertThat(summary.refunded()).isEqualByComparingTo("20.00");
                assertThat(summary.refundable()).isEqualByComparingTo("30.00");
        }

        @Test
        void aFailedPaymentHasNothingToRefund() {
                pay(customerId, "order-1", PaymentStatus.FAILED);

                assertThat(paymentQueryService.findPayments(customerId).getFirst().refundable()).isEqualByComparingTo("0");
        }

        @Test
        void timelineListsEventsOldestFirst() {
                UUID paymentId = pay(customerId, "order-1", PaymentStatus.SUCCEEDED);
                refundService.refund(paymentId, UUID.randomUUID().toString(), new BigDecimal("20.00"));

                assertThat(paymentQueryService.getTimeline(customerId, paymentId))
                        .extracting(TimelineEntry::type)
                        .containsExactly(PaymentEventType.PAYMENT_SUCCEEDED, PaymentEventType.REFUND_SUCCEEDED);
        }

        @Test
        void anotherCustomersPaymentIsNotFound() {
                UUID paymentId = pay("someone-else", "order-1", PaymentStatus.SUCCEEDED);

                assertThatThrownBy(() -> paymentQueryService.getTimeline(customerId, paymentId))
                        .isInstanceOf(PaymentNotFoundException.class);
        }

        private UUID pay(String customer, String orderReference, PaymentStatus status) {
                return paymentService.createPayment(customer, orderReference, new BigDecimal("50.00"), "GBP", status,
                        "Test payment").getId();
        }
}
