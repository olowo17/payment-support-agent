package com.payment.agent_ai.security;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.service.PaymentService;
import com.payment.agent_ai.service.RefundClaimService;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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

	@Autowired
	private PaymentService paymentService;

	@Autowired
	private RefundClaimService refundClaimService;

	@Test
	void theTokenSaysWhoYouAreAndWhatYouCanDo() throws Exception {
		BigDecimal amount = new BigDecimal("35.00");
		UUID paymentId = paymentService.createPayment("dan", "order-1", amount, "GBP", PaymentStatus.SUCCEEDED,
				"Payment accepted").getId();
		UUID claimId = refundClaimService.claim("dan", paymentId, amount, "Charged twice").getId();

		tokenFor("auth0|dan", "customer");
		mockMvc.perform(get("/payments/{id}/timeline", paymentId).header("Authorization", "Bearer a-token"))
				.andExpect(status().isOk());
		mockMvc.perform(post("/refund-claims/{id}/approve", claimId).header("Authorization", "Bearer a-token"))
				.andExpect(status().isForbidden());

		tokenFor("auth0|sam", "staff");
		mockMvc.perform(post("/refund-claims/{id}/approve", claimId).header("Authorization", "Bearer a-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.decidedBy").value("sam"));
	}

	@Test
	void aDanFromAnotherKindOfLoginIsRefused() throws Exception {
		tokenFor("google-oauth2|dan", "customer");
		mockMvc.perform(get("/payments").header("Authorization", "Bearer a-token")).andExpect(status().isUnauthorized());
	}

	@Test
	void theTestPasswordNoLongerWorks() throws Exception {
		mockMvc.perform(get("/payments").with(httpBasic("dan", "local-only"))).andExpect(status().isUnauthorized());
	}

	@Test
	void otherAppsCanFindOutHowToLogIn() throws Exception {
		mockMvc.perform(post("/mcp")).andExpect(status().isUnauthorized())
				.andExpect(header().string("WWW-Authenticate", containsString("resource_metadata=\""
						+ "https://d3411ernmmkxp7.cloudfront.net/.well-known/oauth-protected-resource/mcp\"")));

		mockMvc.perform(get("/.well-known/oauth-protected-resource/mcp")).andExpect(status().isOk())
				.andExpect(jsonPath("$.resource").value("https://d3411ernmmkxp7.cloudfront.net/mcp"))
				.andExpect(jsonPath("$.authorization_servers[0]").value(containsString("auth0.com")));
	}

	private void tokenFor(String id, String role) {
		when(tokens.decode("a-token")).thenReturn(Jwt.withTokenValue("a-token").header("alg", "RS256")
				.subject(id).claim("https://payment-support-agent/role", role).build());
	}

}
