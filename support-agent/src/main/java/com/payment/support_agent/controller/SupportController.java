package com.payment.support_agent.controller;

import com.payment.support_agent.dto.ChatRequest;
import com.payment.support_agent.dto.ChatResponse;
import com.payment.support_agent.support.SupportChat;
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
