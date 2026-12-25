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
@Table(name = "payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private String customerId;
    private BigDecimal amount;
    private String currency;
    private Instant createdAt;
    private String orderReference;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    public Payment(String customerId, String orderReference, BigDecimal amount, String currency, PaymentStatus status) {
        this.customerId = customerId;
        this.orderReference = orderReference;
        this.amount = amount.setScale(2, RoundingMode.UNNECESSARY);
        this.currency = currency;
        this.status = status;
        this.createdAt = Instant.now();
    }
}
