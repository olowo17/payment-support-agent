package com.payment.agent_ai.controller;

import com.payment.agent_ai.dto.ChatRequest;
import com.payment.agent_ai.dto.ChatResponse;
import com.payment.agent_ai.support.SupportChat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SupportController {

	private final SupportChat supportChat;

	// X-Customer-Id stands in for a real login. Anyone can send any value, so this is for local use only.
	@PostMapping("/support/chat")
	public ChatResponse chat(@RequestHeader("X-Customer-Id") @NotBlank String customerId,
			@Valid @RequestBody ChatRequest request) {
		return supportChat.chat(customerId, request.conversationId(), request.message());
	}

}
