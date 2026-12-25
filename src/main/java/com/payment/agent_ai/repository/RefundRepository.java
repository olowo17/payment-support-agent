package com.payment.agent_ai.repository;

import com.payment.agent_ai.model.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface RefundRepository extends JpaRepository<Refund, UUID> {
    Optional<Refund> findByIdempotencyKey(String idempotencyKey);

    @Query("select coalesce(sum(r.amount), 0) from Refund r where r.paymentId= :paymentId")
    BigDecimal sumAmountByPaymentId(UUID paymentId);
}
