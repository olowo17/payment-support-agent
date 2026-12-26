package com.payment.agent_ai.service;

import com.payment.agent_ai.model.*;
import com.payment.agent_ai.repository.LedgerEntryRepository;
import com.payment.agent_ai.repository.PaymentEventRepository;
import com.payment.agent_ai.repository.PaymentRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class PaymentService {

        private final PaymentRepository paymentRepository;
        private final LedgerEntryRepository ledgerEntryRepository;
        private final PaymentEventRepository paymentEventRepository;

        @Transactional
        public Payment createPayment(String customerId, String orderReference, BigDecimal amount, String currency,
                                     PaymentStatus status, String detail) {
                Payment payment = paymentRepository.save(new Payment(customerId, orderReference, amount, currency, status));
                if (status == PaymentStatus.SUCCEEDED) {
                        ledgerEntryRepository.saveAll(LedgerEntry.forPayment(payment));
                }
                paymentEventRepository.save(new PaymentEvent(payment.getId(), eventTypeFor(status), detail));
                return payment;
        }

        private PaymentEventType eventTypeFor(PaymentStatus status) {
                return switch (status) {
                        case PENDING -> PaymentEventType.PAYMENT_PENDING;
                        case SUCCEEDED -> PaymentEventType.PAYMENT_SUCCEEDED;
                        case FAILED -> PaymentEventType.PAYMENT_FAILED;
                };
        }

}