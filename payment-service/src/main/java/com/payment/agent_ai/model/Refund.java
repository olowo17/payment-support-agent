package com.payment.agent_ai.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refunds")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Refund {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID paymentId;

    private String idempotencyKey;

    private BigDecimal amount;

    private Instant createdAt;

    public Refund(UUID paymentId, String idempotencyKey, BigDecimal amount) {
        this.paymentId = paymentId;
        this.idempotencyKey = idempotencyKey;
        this.amount = amount.setScale(2, RoundingMode.UNNECESSARY);
        this.createdAt = Instant.now();
    }
}
