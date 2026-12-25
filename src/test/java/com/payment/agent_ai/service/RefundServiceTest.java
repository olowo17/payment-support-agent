package com.payment.agent_ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.tuple;

import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.exception.IdempotencyConflictException;
import com.payment.agent_ai.exception.PaymentNotRefundableException;
import com.payment.agent_ai.exception.RefundExceedsPaymentException;
import com.payment.agent_ai.model.*;
import com.payment.agent_ai.repository.LedgerEntryRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import com.payment.agent_ai.repository.PaymentEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestContainersConfiguration.class)
class RefundServiceTest {

        private static final BigDecimal TWENTY = new BigDecimal("20.00");

        @Autowired
        private PaymentEventRepository paymentEventRepository;

        @Autowired
        private PaymentService paymentService;

        @Autowired
        private RefundService refundService;

        @Autowired
        private LedgerEntryRepository ledgerEntryRepository;

        private UUID paymentId;
        private String key;

        @BeforeEach
        void createFiftyPoundPayment() {
                paymentId = paymentService.createPayment("customer-1", "order-1", new BigDecimal("50.00"), "GBP",
                        PaymentStatus.SUCCEEDED, "Payment accepted").getId();
                key = UUID.randomUUID().toString();
        }

        @Test
        void sameRefundSentTwicePaysOnce() {
                Refund first = refundService.refund(paymentId, key, TWENTY).refund();
                Refund second = refundService.refund(paymentId, key, TWENTY).refund();

                assertThat(second.getId()).isEqualTo(first.getId());
                assertThat(merchantBalance()).isEqualByComparingTo("30.00");
        }

        @Test
        void sameRefundSentAtTheSameTimePaysOnce() throws Exception {
                List<Future<Refund>> results = runTogether(8, i -> key);

                Set<UUID> refundIds = new HashSet<>();
                for (Future<Refund> result : results) {
                        refundIds.add(result.get().getId());
                }
                assertThat(refundIds).hasSize(1);
                assertThat(merchantBalance()).isEqualByComparingTo("30.00");
        }

        @Test
        void differentRefundsAtTheSameTimeCannotExceedThePayment() throws Exception {
                runTogether(8, i -> key + i);

                assertThat(merchantBalance()).isEqualByComparingTo("10.00");
        }

        @Test
        void sameKeyWithADifferentAmountIsRejected() {
                refundService.refund(paymentId, key, TWENTY);

                assertThatThrownBy(() -> refundService.refund(paymentId, key, new BigDecimal("10.00")))
                                .isInstanceOf(IdempotencyConflictException.class);
        }

        @Test
        void refundingMoreThanIsLeftIsRejected() {
                refundService.refund(paymentId, key, TWENTY);

                assertThatThrownBy(() -> refundService.refund(paymentId, "another-" + key, new BigDecimal("30.01")))
                                .isInstanceOf(RefundExceedsPaymentException.class);
        }

        private List<Future<Refund>> runTogether(int count, IntFunction<String> keyFor) throws Exception {
                List<Callable<Refund>> requests = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                        String requestKey = keyFor.apply(i);
                        requests.add(() -> refundService.refund(paymentId, requestKey, TWENTY).refund());
                }
                try (ExecutorService threads = Executors.newFixedThreadPool(count)) {
                        return threads.invokeAll(requests);
                }
        }

        private BigDecimal merchantBalance() {
                return ledgerEntryRepository.findAll().stream()
                                .filter(entry -> entry.getPaymentId().equals(paymentId))
                                .filter(entry -> entry.getAccount() == LedgerAccount.MERCHANT)
                                .map(LedgerEntry::getAmount)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        @Test
        void aFailedPaymentMovesNoMoneyAndCannotBeRefunded() {
                paymentId = paymentService.createPayment("customer-1", "order-1", new BigDecimal("50.00"), "GBP",
                        PaymentStatus.FAILED, "Card declined").getId();

                assertThatThrownBy(() -> refundService.refund(paymentId, key, TWENTY))
                        .isInstanceOf(PaymentNotRefundableException.class);
                assertThat(merchantBalance()).isEqualByComparingTo("0");
        }

        @Test
        void eventsRecordWhatHappenedIncludingRefusals() {
                refundService.refund(paymentId, key, TWENTY);
                refundService.refund(paymentId, key, TWENTY);
                assertThatThrownBy(() -> refundService.refund(paymentId, "another-" + key, new BigDecimal("30.01")))
                        .isInstanceOf(RefundExceedsPaymentException.class);

                assertThat(paymentEventRepository.findByPaymentIdOrderByCreatedAt(paymentId))
                        .extracting(PaymentEvent::getType, PaymentEvent::getDetail)
                        .containsExactly(
                                tuple(PaymentEventType.PAYMENT_SUCCEEDED, "Payment accepted"),
                                tuple(PaymentEventType.REFUND_SUCCEEDED, "Refunded 20.00 GBP"),
                                tuple(PaymentEventType.REFUND_REFUSED, "Cannot refund 30.01, only 30.00 is left to refund"));
        }

}