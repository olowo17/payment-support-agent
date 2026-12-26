package com.payment.agent_ai.repository;

import com.payment.agent_ai.model.ChatTurn;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatTurnRepository extends JpaRepository<ChatTurn, UUID> {

	List<ChatTurn> findByConversationIdAndCustomerIdOrderByCreatedAt(UUID conversationId, String customerId);

}
