package com.payment.support_agent.security;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
	void anyoneCanOpenThePageButNotWhatIsBehindIt() throws Exception {
		mockMvc.perform(get("/")).andExpect(status().isOk());
		mockMvc.perform(get("/index.html")).andExpect(status().isOk());
		mockMvc.perform(get("/page/app.js")).andExpect(status().isOk());
		mockMvc.perform(get("/page/auth0-spa-js-2.32.0.js")).andExpect(status().isOk())
				.andExpect(content().string(containsString("createAuth0Client")));
		mockMvc.perform(get("/page/settings")).andExpect(status().isOk());
		mockMvc.perform(get("/page/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void thePageKnowsWhoIsStaff() throws Exception {
		mockMvc.perform(get("/page/me").with(httpBasic("sam", "local-only")))
				.andExpect(jsonPath("$.name").value("sam")).andExpect(jsonPath("$.role").value("staff"));
		mockMvc.perform(get("/page/me").with(httpBasic("dan", "local-only")))
				.andExpect(jsonPath("$.role").value("customer"));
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
