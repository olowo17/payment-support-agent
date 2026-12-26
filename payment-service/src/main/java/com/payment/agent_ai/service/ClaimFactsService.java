package com.payment.agent_ai.service;

import com.payment.agent_ai.dto.ClaimFacts;
import com.payment.agent_ai.dto.ClaimFacts.ClaimSummary;
import com.payment.agent_ai.dto.PaymentSummary;
import com.payment.agent_ai.exception.PaymentNotFoundException;
import com.payment.agent_ai.model.Payment;
import com.payment.agent_ai.model.RefundClaim;
import com.payment.agent_ai.repository.PaymentRepository;
import com.payment.agent_ai.repository.RefundClaimRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ClaimFactsService {

        private final RefundClaimService refundClaimService;
        private final RefundClaimRepository refundClaimRepository;
        private final PaymentRepository paymentRepository;
        private final PaymentQueryService paymentQueryService;

        /** Gathers the facts about a claim that is still waiting for a decision. */
        public ClaimFacts factsFor(UUID claimId) {
                RefundClaim claim = refundClaimService.getPending(claimId);
                Payment payment = paymentRepository.findById(claim.getPaymentId())
                                .orElseThrow(() -> new PaymentNotFoundException(claim.getPaymentId()));
                List<PaymentSummary> payments = paymentQueryService.findPayments(payment.getCustomerId(), payment.getOrderReference());
                List<ClaimSummary> claims = refundClaimRepository
                                .findByPaymentIdInOrderByCreatedAt(payments.stream().map(PaymentSummary::paymentId).toList()).stream()
                                .map(c -> new ClaimSummary(c.getId(), c.getPaymentId(), c.getAmount(), c.getStatus()))
                                .toList();
                return new ClaimFacts(claim.getId(), payment.getId(), claim.getAmount(), claim.getReason(), payments, claims,
                                paymentQueryService.getTimeline(payment.getCustomerId(), payment.getId()));
        }

}