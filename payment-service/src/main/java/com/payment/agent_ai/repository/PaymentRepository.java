package com.payment.agent_ai.repository;

import com.payment.agent_ai.model.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(UUID id);

    List<Payment> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    List<Payment> findByCustomerIdAndOrderReferenceOrderByCreatedAtDesc(String customerId, String orderReference);

    boolean existsByIdAndCustomerId(UUID id, String customerId);
}
