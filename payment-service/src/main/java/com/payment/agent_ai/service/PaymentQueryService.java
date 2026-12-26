package com.payment.agent_ai.service;

import com.payment.agent_ai.dto.PaymentSummary;
import com.payment.agent_ai.dto.TimelineEntry;
import com.payment.agent_ai.exception.PaymentNotFoundException;
import com.payment.agent_ai.model.Payment;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.repository.PaymentEventRepository;
import com.payment.agent_ai.repository.PaymentRepository;
import com.payment.agent_ai.repository.RefundRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentQueryService {

        private final PaymentRepository paymentRepository;
        private final RefundRepository refundRepository;
        private final PaymentEventRepository paymentEventRepository;

        public List<PaymentSummary> findPayments(String customerId) {
                return paymentRepository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                                .map(this::summarise)
                                .toList();
        }

        public List<PaymentSummary> findPayments(String customerId, String orderReference) {
                return paymentRepository.findByCustomerIdAndOrderReferenceOrderByCreatedAtDesc(customerId, orderReference).stream()
                                .map(this::summarise)
                                .toList();
        }

        public List<TimelineEntry> getTimeline(String customerId, UUID paymentId) {
                if (!paymentRepository.existsByIdAndCustomerId(paymentId, customerId)) {
                        throw new PaymentNotFoundException(paymentId);
                }
                return paymentEventRepository.findByPaymentIdOrderByCreatedAt(paymentId).stream()
                                .map(event -> new TimelineEntry(event.getCreatedAt(), event.getType(), event.getDetail()))
                                .toList();
        }

        private PaymentSummary summarise(Payment payment) {
                BigDecimal refunded = refundRepository.sumAmountByPaymentId(payment.getId());
                BigDecimal refundable = payment.getStatus() == PaymentStatus.SUCCEEDED
                                ? payment.getAmount().subtract(refunded)
                                : BigDecimal.ZERO;
                return new PaymentSummary(payment.getId(), payment.getOrderReference(), payment.getStatus(),
                                payment.getCurrency(), payment.getAmount(), refunded, refundable, payment.getCreatedAt());
        }

}