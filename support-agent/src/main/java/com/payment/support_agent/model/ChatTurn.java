package com.payment.support_agent.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One question from the customer and the answer they got. */
@Entity
@Table(name = "chat_turns")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatTurn {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private UUID conversationId;

	private String customerId;

	private String question;

	private String answer;

	private Instant createdAt;

	public ChatTurn(UUID conversationId, String customerId, String question, String answer) {
		this.conversationId = conversationId;
		this.customerId = customerId;
		this.question = question;
		this.answer = answer;
		this.createdAt = Instant.now();
	}

}
