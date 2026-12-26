package com.payment.agent_ai.repository;

import com.payment.agent_ai.model.RefundClaim;
import com.payment.agent_ai.model.RefundClaimStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RefundClaimRepository extends JpaRepository<RefundClaim, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from RefundClaim c where c.id = :id")
	Optional<RefundClaim> findByIdForUpdate(UUID id);

	boolean existsByPaymentIdAndStatus(UUID paymentId, RefundClaimStatus status);

	List<RefundClaim> findByStatusOrderByCreatedAt(RefundClaimStatus status);

	List<RefundClaim> findByPaymentIdInOrderByCreatedAt(List<UUID> paymentIds);

}
