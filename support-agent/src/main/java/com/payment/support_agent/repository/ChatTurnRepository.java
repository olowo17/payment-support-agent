package com.payment.support_agent.repository;

import com.payment.support_agent.model.ChatTurn;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatTurnRepository extends JpaRepository<ChatTurn, UUID> {

	List<ChatTurn> findByConversationIdAndCustomerIdOrderByCreatedAt(UUID conversationId, String customerId);

}
