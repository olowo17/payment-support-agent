package com.payment.support_agent.support;

import com.payment.support_agent.dto.ChatResponse;
import com.payment.support_agent.exception.ConversationNotFoundException;
import com.payment.support_agent.model.ChatTurn;
import com.payment.support_agent.repository.ChatTurnRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SupportChat {

	private static final int REMEMBERED_TURNS = 10;

	private final ChatTurnRepository chatTurnRepository;
	private final ChatLimiter chatLimiter;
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
		// Counted before asking Claude, because a failed answer can still cost money
		chatLimiter.countMessage(customerId);
		List<ChatTurn> recent = history.subList(Math.max(0, history.size() - REMEMBERED_TURNS), history.size());
		String reply = supportAgent.answer(recent, message);
		// Saved only once we have an answer, so a failed call leaves nothing half-finished
		chatTurnRepository.save(new ChatTurn(conversationId, customerId, message, reply));
		return new ChatResponse(conversationId, reply);
	}

}
