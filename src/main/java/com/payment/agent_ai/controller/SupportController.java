package com.payment.agent_ai.controller;

import com.payment.agent_ai.dto.ChatRequest;
import com.payment.agent_ai.dto.ChatResponse;
import com.payment.agent_ai.support.SupportChat;
import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SupportController {

	private final SupportChat supportChat;

	@PostMapping("/support/chat")
	public ChatResponse chat(Principal customer, @Valid @RequestBody ChatRequest request) {
		return supportChat.chat(customer.getName(), request.conversationId(), request.message());
	}

}
