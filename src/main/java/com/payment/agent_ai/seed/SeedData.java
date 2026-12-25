package com.payment.agent_ai.seed;

import com.payment.agent_ai.exception.RefundExceedsPaymentException;
import com.payment.agent_ai.model.Payment;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.service.PaymentQueryService;
import com.payment.agent_ai.service.PaymentService;
import com.payment.agent_ai.service.RefundService;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("seed")
@RequiredArgsConstructor
public class SeedData implements ApplicationRunner {

        private final PaymentService paymentService;
        private final RefundService refundService;
        private final PaymentQueryService paymentQueryService;

        @Override
        @Transactional
        public void run(ApplicationArguments args) {
                if (!paymentQueryService.findPayments("alice").isEmpty()) {
                        return;
                }

                // A normal payment
                pay("alice", "order-1001", "50.00", PaymentStatus.SUCCEEDED, "Payment accepted");

                // A declined card
                pay("ben", "order-1002", "80.00", PaymentStatus.FAILED, "Card declined: insufficient funds");

                // A partial refund, then a request for more than was left
                Payment chloes = pay("chloe", "order-1003", "50.00", PaymentStatus.SUCCEEDED, "Payment accepted");
                refundService.refund(chloes.getId(), "seed-chloe-1", new BigDecimal("20.00"));
                try {
                        refundService.refund(chloes.getId(), "seed-chloe-2", new BigDecimal("40.00"));
                } catch (RefundExceedsPaymentException expected) {
                        // The refusal is the point: it leaves a REFUND_REFUSED event
                }

                // Charged twice for one order
                pay("dan", "order-1004", "35.00", PaymentStatus.SUCCEEDED, "Payment accepted");
                pay("dan", "order-1004", "35.00", PaymentStatus.SUCCEEDED, "Payment accepted");

                // Still waiting for the bank
                pay("ella", "order-1005", "120.00", PaymentStatus.PENDING, "Waiting for the bank to confirm");
        }

        private Payment pay(String customerId, String orderReference, String amount, PaymentStatus status, String detail) {
                return paymentService.createPayment(customerId, orderReference, new BigDecimal(amount), "GBP", status, detail);
        }

}