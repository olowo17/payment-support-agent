package com.payment.agent_ai.service;

import com.payment.agent_ai.exception.IdempotencyConflictException;
import com.payment.agent_ai.exception.PaymentNotFoundException;
import com.payment.agent_ai.exception.PaymentNotRefundableException;
import com.payment.agent_ai.exception.RefundExceedsPaymentException;
import com.payment.agent_ai.model.*;
import com.payment.agent_ai.repository.LedgerEntryRepository;
import com.payment.agent_ai.repository.PaymentEventRepository;
import com.payment.agent_ai.repository.PaymentRepository;
import com.payment.agent_ai.repository.RefundRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@RequiredArgsConstructor
public class RefundService {

        private final PaymentRepository paymentRepository;
        private final RefundRepository refundRepository;
        private final LedgerEntryRepository ledgerEntryRepository;
        private final PaymentEventRepository paymentEventRepository;

        @Transactional(noRollbackFor = {PaymentNotRefundableException.class, RefundExceedsPaymentException.class})
        public RefundResult refund(UUID paymentId, String idempotencyKey,
                                   @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount) {
                // 1. Lock the payment, so refunds on it run one at a time
                Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                                .orElseThrow(() -> new PaymentNotFoundException(paymentId));

                // 2. Seen this key before? Return the original refund and move no money
                Optional<Refund> existing = refundRepository.findByIdempotencyKey(idempotencyKey);
                if (existing.isPresent()) {
                        return new RefundResult(requireSameRequest(existing.get(), paymentId, amount), false);
                }

                // 3. Did the customer actually pay?
                if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
                        throw refused(paymentId, new PaymentNotRefundableException(payment.getStatus()));
                }

                // 4. Is there enough left to refund?
                BigDecimal remaining = payment.getAmount().subtract(refundRepository.sumAmountByPaymentId(paymentId));
                if (amount.compareTo(remaining) > 0) {
                        throw refused(paymentId, new RefundExceedsPaymentException(amount, remaining));
                }

                // 5. Save the refund and move the money
                Refund refund = refundRepository.save(new Refund(paymentId, idempotencyKey, amount));
                ledgerEntryRepository.saveAll(LedgerEntry.forRefund(payment, refund));
                paymentEventRepository.save(new PaymentEvent(paymentId, PaymentEventType.REFUND_SUCCEEDED,
                        "Refunded " + refund.getAmount() + " " + payment.getCurrency()));
                return new RefundResult(refund, true);
        }

        private RuntimeException refused(UUID paymentId, RuntimeException reason) {
                paymentEventRepository.save(new PaymentEvent(paymentId, PaymentEventType.REFUND_REFUSED, reason.getMessage()));
                return reason;
        }

        private Refund requireSameRequest(Refund existing, UUID paymentId, BigDecimal amount) {
                boolean sameRequest = existing.getPaymentId().equals(paymentId)
                                && existing.getAmount().compareTo(amount) == 0;
                if (!sameRequest) {
                        throw new IdempotencyConflictException(existing.getIdempotencyKey());
                }
                return existing;
        }

}