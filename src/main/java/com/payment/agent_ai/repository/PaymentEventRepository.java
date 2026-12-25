package com.payment.agent_ai.repository;

import com.payment.agent_ai.model.PaymentEvent;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, UUID> {

        List<PaymentEvent> findByPaymentIdOrderByCreatedAt(UUID paymentId);

}