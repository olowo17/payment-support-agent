package com.payment.agent_ai.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payment_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentEvent {

        @Id
        @GeneratedValue(strategy = GenerationType.UUID)
        private UUID id;

        private UUID paymentId;

        @Enumerated(EnumType.STRING)
        private PaymentEventType type;

        private String detail;

        private Instant createdAt;

        public PaymentEvent(UUID paymentId, PaymentEventType type, String detail) {
                this.paymentId = paymentId;
                this.type = type;
                this.detail = detail;
                this.createdAt = Instant.now();
        }

}