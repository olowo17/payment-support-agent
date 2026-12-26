package com.payment.agent_ai.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.exception.ConversationNotFoundException;
import com.payment.agent_ai.model.ChatTurn;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@Import(TestContainersConfiguration.class)
class SupportChatTest {

	@MockitoBean
	private SupportAgent supportAgent;

	@Autowired
	private SupportChat supportChat;

	private UUID conversationId;

	@BeforeEach
	void danAsksForARefund() {
		when(supportAgent.answer(any(), any(), any())).thenReturn("Which order is it for?");
		conversationId = supportChat.chat("dan", null, "I want a refund").conversationId();
	}

	@Test
	void theNextMessageRemembersTheLastOne() {
		supportChat.chat("dan", conversationId, "order-1004");

		ArgumentCaptor<List<ChatTurn>> history = ArgumentCaptor.captor();
		verify(supportAgent).answer(eq("dan"), history.capture(), eq("order-1004"));
		assertThat(history.getValue()).singleElement().satisfies(turn -> {
			assertThat(turn.getQuestion()).isEqualTo("I want a refund");
			assertThat(turn.getAnswer()).isEqualTo("Which order is it for?");
		});
	}

	@Test
	void anotherCustomerCannotJoinTheConversation() {
		assertThatThrownBy(() -> supportChat.chat("alice", conversationId, "What did I say?"))
				.isInstanceOf(ConversationNotFoundException.class);
	}

}
