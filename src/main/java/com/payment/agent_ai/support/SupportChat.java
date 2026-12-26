package com.payment.agent_ai.support;

import com.payment.agent_ai.dto.ChatResponse;
import com.payment.agent_ai.exception.ConversationNotFoundException;
import com.payment.agent_ai.model.ChatTurn;
import com.payment.agent_ai.repository.ChatTurnRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SupportChat {

	private final ChatTurnRepository chatTurnRepository;
	private final SupportAgent supportAgent;

	/** Starts a conversation when conversationId is null, otherwise carries on with that one. */
	public ChatResponse chat(String customerId, UUID conversationId, String message) {
		if (conversationId == null) {
			return answer(customerId, UUID.randomUUID(), List.of(), message);
		}
		List<ChatTurn> history = chatTurnRepository
				.findByConversationIdAndCustomerIdOrderByCreatedAt(conversationId, customerId);
		if (history.isEmpty()) {
			throw new ConversationNotFoundException(conversationId);
		}
		return answer(customerId, conversationId, history, message);
	}

	private ChatResponse answer(String customerId, UUID conversationId, List<ChatTurn> history, String message) {
		String reply = supportAgent.answer(customerId, history, message);
		// Saved only once we have an answer, so a failed call leaves nothing half-finished
		chatTurnRepository.save(new ChatTurn(conversationId, customerId, message, reply));
		return new ChatResponse(conversationId, reply);
	}

}
