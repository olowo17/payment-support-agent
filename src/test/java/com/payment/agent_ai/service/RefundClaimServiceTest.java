package com.payment.agent_ai.service;

import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.dto.TimelineEntry;
import com.payment.agent_ai.exception.PaymentNotFoundException;
import com.payment.agent_ai.exception.RefundClaimConflictException;
import com.payment.agent_ai.exception.RefundExceedsPaymentException;
import com.payment.agent_ai.model.PaymentEventType;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.model.RefundClaim;
import com.payment.agent_ai.model.RefundClaimStatus;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestContainersConfiguration.class)
class RefundClaimServiceTest {

    private static final BigDecimal THIRTY_FIVE = new BigDecimal("35.00");

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentQueryService paymentQueryService;

    @Autowired
    private RefundService refundService;

    @Autowired
    private RefundClaimService refundClaimService;

    private String customerId;
    private UUID paymentId;

    @BeforeEach
    void createPayment() {
        customerId = "customer-" + UUID.randomUUID();
        paymentId = paymentService.createPayment(customerId, "order-1", THIRTY_FIVE, "GBP",
                PaymentStatus.SUCCEEDED, "Payment accepted").getId();
    }

    @Test
    void claimingMovesNoMoney() {
        RefundClaim claim = claim();

        assertThat(claim.getStatus()).isEqualTo(RefundClaimStatus.PENDING);
        assertThat(refunded()).isEqualByComparingTo("0");
    }

    @Test
    void approvingTwicePaysOnce() {
        UUID claimId = claim().getId();

        refundClaimService.approve(claimId, "staff-1");
        RefundClaim approvedAgain = refundClaimService.approve(claimId, "staff-2");

        assertThat(refunded()).isEqualByComparingTo("35.00");
        assertThat(approvedAgain.getDecidedBy()).isEqualTo("staff-1");
    }

    @Test
    void aRejectedClaimMovesNoMoneyAndCannotBeApproved() {
        UUID claimId = claim().getId();
        refundClaimService.reject(claimId, "staff-1");

        assertThatThrownBy(() -> refundClaimService.approve(claimId, "staff-1"))
                .isInstanceOf(RefundClaimConflictException.class);
        assertThat(refunded()).isEqualByComparingTo("0");
    }

    @Test
    void onlyOneClaimPerPaymentCanBeWaiting() {
        claim();

        assertThatThrownBy(this::claim).isInstanceOf(RefundClaimConflictException.class);
    }

    @Test
    void anotherCustomersPaymentCannotBeClaimed() {
        assertThatThrownBy(() -> refundClaimService.claim("someone-else", paymentId, THIRTY_FIVE, "Charged twice"))
                .isInstanceOf(PaymentNotFoundException.class);
    }

    @Test
    void approvingWhenTheMoneyIsAlreadyRefundedPaysNothingAndLeavesAnEvent() {
        UUID claimId = claim().getId();
        refundService.refund(paymentId, UUID.randomUUID().toString(), THIRTY_FIVE);

        assertThatThrownBy(() -> refundClaimService.approve(claimId, "staff-1"))
                .isInstanceOf(RefundExceedsPaymentException.class);

        assertThat(refunded()).isEqualByComparingTo("35.00");
        assertThat(paymentQueryService.getTimeline(customerId, paymentId))
                .extracting(TimelineEntry::type)
                .containsExactly(PaymentEventType.PAYMENT_SUCCEEDED, PaymentEventType.REFUND_CLAIMED,
                        PaymentEventType.REFUND_SUCCEEDED, PaymentEventType.REFUND_REFUSED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-5.00", "0.00", "10.005"})
    void refusesAnAmountThatMakesNoSense(BigDecimal amount) {
        assertThatThrownBy(() -> refundClaimService.claim(customerId, paymentId, amount, "Charged twice"))
                .isInstanceOf(ConstraintViolationException.class);
    }

    private RefundClaim claim() {
        return refundClaimService.claim(customerId, paymentId, THIRTY_FIVE, "Charged twice");
    }

    private BigDecimal refunded() {
        return paymentQueryService.findPayments(customerId).getFirst().refunded();
    }

}
