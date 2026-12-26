package com.payment.agent_ai.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.service.PaymentService;
import com.payment.agent_ai.service.RefundClaimService;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestContainersConfiguration.class)
class SecurityConfigTest {

	private static final BigDecimal THIRTY_FIVE = new BigDecimal("35.00");
	private static final RequestPostProcessor DAN = httpBasic("dan", "local-only");
	private static final RequestPostProcessor ALICE = httpBasic("alice", "local-only");
	private static final RequestPostProcessor SAM = httpBasic("sam", "local-only");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PaymentService paymentService;

	@Autowired
	private RefundClaimService refundClaimService;

	private UUID dansPaymentId;

	@BeforeEach
	void createPayment() {
		dansPaymentId = paymentService.createPayment("dan", "order-1", THIRTY_FIVE, "GBP", PaymentStatus.SUCCEEDED,
				"Payment accepted").getId();
	}

	@Test
	void youMustLogInWithTheRightPassword() throws Exception {
		mockMvc.perform(get("/refund-claims")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/refund-claims").with(httpBasic("sam", "wrong"))).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/refund-claims").with(SAM)).andExpect(status().isOk());
	}

	@ParameterizedTest
	@ValueSource(strings = {"/payments", "/payments/{id}/refunds", "/refund-claims/{id}/review",
			"/refund-claims/{id}/approve", "/refund-claims/{id}/reject"})
	void aCustomerCannotDoStaffWork(String path) throws Exception {
		mockMvc.perform(post(path, dansPaymentId).with(DAN)).andExpect(status().isForbidden());
	}

	@Test
	void aCustomerCanOnlyClaimTheirOwnPayment() throws Exception {
		mockMvc.perform(claim().with(ALICE)).andExpect(status().isNotFound());
		mockMvc.perform(claim().with(DAN)).andExpect(status().isCreated());
	}

	@Test
	void aDecisionIsRecordedUnderTheLoggedInName() throws Exception {
		UUID claimId = refundClaimService.claim("dan", dansPaymentId, THIRTY_FIVE, "Charged twice").getId();

		mockMvc.perform(post("/refund-claims/{id}/approve", claimId).with(SAM))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.decidedBy").value("sam"));
	}

	private MockHttpServletRequestBuilder claim() {
		return post("/payments/{id}/refund-claims", dansPaymentId)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"amount": 35.00, "reason": "Charged twice"}""");
	}

}
