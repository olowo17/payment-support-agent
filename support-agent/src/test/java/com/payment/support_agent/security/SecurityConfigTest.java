package com.payment.support_agent.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payment.support_agent.TestContainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestContainersConfiguration.class)
class SecurityConfigTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void youMustLogIn() throws Exception {
		mockMvc.perform(post("/support/chat")).andExpect(status().isUnauthorized());
	}

	@Test
	void onlyCustomersCanChat() throws Exception {
		mockMvc.perform(post("/support/chat").with(httpBasic("sam", "local-only"))).andExpect(status().isForbidden());
	}

	@Test
	void onlyStaffCanAskForAReview() throws Exception {
		mockMvc.perform(post("/refund-claims/{id}/review", UUID.randomUUID()).with(httpBasic("dan", "local-only")))
				.andExpect(status().isForbidden());
	}

}
