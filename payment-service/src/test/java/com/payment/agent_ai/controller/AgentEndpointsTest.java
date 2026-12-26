package com.payment.agent_ai.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** The endpoints the support agent uses. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestContainersConfiguration.class)
class AgentEndpointsTest {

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

	private String orderReference;
	private UUID paymentId;
	private UUID claimId;

	@BeforeEach
	void danClaimsARefund() {
		orderReference = "order-" + UUID.randomUUID();
		paymentId = paymentService.createPayment("dan", orderReference, THIRTY_FIVE, "GBP", PaymentStatus.SUCCEEDED,
				"Payment accepted").getId();
		claimId = refundClaimService.claim("dan", paymentId, THIRTY_FIVE, "Charged twice").getId();
	}

	@Test
	void customersOnlySeeTheirOwnPayments() throws Exception {
		mockMvc.perform(get("/payments").param("orderReference", orderReference).with(DAN))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].paymentId").value(paymentId.toString()));
		mockMvc.perform(get("/payments").param("orderReference", orderReference).with(ALICE))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void customersOnlySeeTheirOwnTimelines() throws Exception {
		mockMvc.perform(get("/payments/{id}/timeline", paymentId).with(DAN))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));
		mockMvc.perform(get("/payments/{id}/timeline", paymentId).with(ALICE)).andExpect(status().isNotFound());
	}

	@Test
	void staffGetTheFactsAboutAClaim() throws Exception {
		UUID otherPaymentId = paymentService.createPayment("dan", orderReference, THIRTY_FIVE, "GBP",
				PaymentStatus.SUCCEEDED, "Payment accepted").getId();
		UUID otherClaimId = refundClaimService.claim("dan", otherPaymentId, THIRTY_FIVE, "Charged twice").getId();

		mockMvc.perform(get("/refund-claims/{id}/facts", claimId).with(SAM))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.uncheckedReason").value("Charged twice"))
				.andExpect(jsonPath("$.paymentsForThisOrder[*].paymentId",
						containsInAnyOrder(paymentId.toString(), otherPaymentId.toString())))
				.andExpect(jsonPath("$.claimsForThisOrderOldestFirst[*].claimId",
						contains(claimId.toString(), otherClaimId.toString())))
				.andExpect(jsonPath("$.claimedPaymentTimeline", hasSize(2)));
	}

	@Test
	void aRecommendationDoesNotDecideTheClaim() throws Exception {
		mockMvc.perform(recommendation().with(SAM))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.recommendation").value("APPROVE"))
				.andExpect(jsonPath("$.status").value("PENDING"));
	}

	@Test
	void adviceCannotBeSavedAfterTheDecision() throws Exception {
		refundClaimService.reject(claimId, "staff-1");

		mockMvc.perform(recommendation().with(SAM)).andExpect(status().isConflict());
	}

	@Test
	void aBadAmountGetsAnErrorThatSaysWhy() throws Exception {
		mockMvc.perform(post("/payments/{id}/refund-claims", paymentId).with(DAN)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"amount": -5, "reason": "Charged twice"}"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail", containsString("amount")));
	}

	@Test
	void customersCannotDoTheReviewersWork() throws Exception {
		mockMvc.perform(get("/refund-claims/{id}/facts", claimId).with(DAN)).andExpect(status().isForbidden());
		mockMvc.perform(recommendation().with(DAN)).andExpect(status().isForbidden());
	}

	private MockHttpServletRequestBuilder recommendation() {
		return put("/refund-claims/{id}/recommendation", claimId)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"recommendation": "APPROVE", "reason": "Paid twice."}""");
	}

}
