package com.payment.support_agent.support;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.payment.support_agent.model.Recommendation;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PaymentClientTest {

	@Test
	void savesTheAdviceWithTheStaffMembersLogin() {
		UUID claimId = UUID.randomUUID();
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer paymentService = MockRestServiceServer.bindTo(builder).build();
		MockHttpServletRequest samsRequest = new MockHttpServletRequest();
		samsRequest.addHeader("Authorization", "Basic sams-login");
		paymentService.expect(requestTo("http://payment-service/refund-claims/" + claimId + "/recommendation"))
				.andExpect(method(HttpMethod.PUT))
				.andExpect(header("Authorization", "Basic sams-login"))
				.andExpect(content().json("{\"recommendation\": \"APPROVE\", \"reason\": \"Paid twice.\"}"))
				.andRespond(withSuccess());

		new PaymentClient(builder, "http://payment-service", samsRequest)
				.recommend(claimId, Recommendation.APPROVE, "Paid twice.");

		paymentService.verify();
	}

}
