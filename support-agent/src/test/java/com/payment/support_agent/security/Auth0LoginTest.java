package com.payment.support_agent.security;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payment.support_agent.TestContainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("auth0")
@Import(TestContainersConfiguration.class)
class Auth0LoginTest {

	@Autowired
	private MockMvc mockMvc;

	/** Stands in for the check with Auth0. */
	@MockitoBean
	private JwtDecoder tokens;

	@Test
	void theTokenSaysWhatYouCanDo() throws Exception {
		// 400 means the login was accepted, and only the message is missing
		tokenFor("auth0|dan", "customer");
		mockMvc.perform(chat().header("Authorization", "Bearer a-token")).andExpect(status().isBadRequest());

		tokenFor("auth0|sam", "staff");
		mockMvc.perform(chat().header("Authorization", "Bearer a-token")).andExpect(status().isForbidden());
	}

	@Test
	void aDanFromAnotherKindOfLoginIsRefused() throws Exception {
		tokenFor("google-oauth2|dan", "customer");
		mockMvc.perform(chat().header("Authorization", "Bearer a-token")).andExpect(status().isUnauthorized());
	}

	@Test
	void theTestPasswordNoLongerWorks() throws Exception {
		mockMvc.perform(chat().with(httpBasic("dan", "local-only"))).andExpect(status().isUnauthorized());
	}

	private MockHttpServletRequestBuilder chat() {
		return post("/support/chat").contentType(MediaType.APPLICATION_JSON).content("{}");
	}

	private void tokenFor(String id, String role) {
		when(tokens.decode("a-token")).thenReturn(Jwt.withTokenValue("a-token").header("alg", "RS256")
				.subject(id).claim("https://payment-support-agent/role", role).build());
	}

}
