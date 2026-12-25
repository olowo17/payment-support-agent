package com.payment.agent_ai.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "ledger_entries")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LedgerEntry {

        @Id
        @GeneratedValue(strategy = GenerationType.UUID)
        private UUID id;

        private UUID paymentId;

        private UUID refundId;

        @Enumerated(EnumType.STRING)
        private LedgerAccount account;

        private BigDecimal amount;

        private String currency;

        private Instant createdAt;

        private LedgerEntry(Payment payment, UUID refundId, LedgerAccount account, BigDecimal amount) {
                this.paymentId = payment.getId();
                this.refundId = refundId;
                this.account = account;
                this.amount = amount;
                this.currency = payment.getCurrency();
                this.createdAt = Instant.now();
        }

        public static List<LedgerEntry> forPayment(Payment payment) {
                return List.of(
                                new LedgerEntry(payment, null, LedgerAccount.CUSTOMER, payment.getAmount().negate()),
                                new LedgerEntry(payment, null, LedgerAccount.MERCHANT, payment.getAmount()));
        }

        public static List<LedgerEntry> forRefund(Payment payment, Refund refund) {
                return List.of(
                                new LedgerEntry(payment, refund.getId(), LedgerAccount.MERCHANT, refund.getAmount().negate()),
                                new LedgerEntry(payment, refund.getId(), LedgerAccount.CUSTOMER, refund.getAmount()));
        }

}