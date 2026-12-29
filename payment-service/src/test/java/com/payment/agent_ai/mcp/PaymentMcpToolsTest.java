package com.payment.agent_ai.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.service.PaymentQueryService;
import com.payment.agent_ai.service.PaymentService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestContainersConfiguration.class)
class PaymentMcpToolsTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private PaymentService paymentService;

        @Autowired
        private PaymentQueryService paymentQueryService;

        private String orderReference;
        private UUID dansPaymentId;

        @BeforeEach
        void createPayment() {
                orderReference = "order-" + UUID.randomUUID();
                dansPaymentId = paymentService.createPayment("dan", orderReference, new BigDecimal("35.00"), "GBP",
                                PaymentStatus.SUCCEEDED, "Payment accepted").getId();
        }

        @Test
        void findsThePaymentsOfTheLoggedInCustomer() throws Exception {
                callTool("dan", "find_payments", "{\"orderReference\": \"%s\"}".formatted(orderReference))
                                .andExpect(jsonPath("$.result.isError").value(false))
                                .andExpect(content().string(containsString(dansPaymentId.toString())));
        }

        @Test
        void anotherCustomerCannotSeeThePayment() throws Exception {
                callTool("alice", "get_timeline", "{\"paymentId\": \"%s\"}".formatted(dansPaymentId))
                                .andExpect(jsonPath("$.result.isError").value(true))
                                .andExpect(content().string(containsString("Payment not found")));
        }

        @Test
        void requestRefundOnlyCreatesAClaimAndMovesNoMoney() throws Exception {
                callTool("dan", "request_refund", """
                                {"paymentId": "%s", "amount": 35.00, "reason": "Charged twice"}""".formatted(dansPaymentId))
                                .andExpect(jsonPath("$.result.isError").value(false))
                                .andExpect(content().string(containsString("PENDING")));

                assertThat(paymentQueryService.findPayments("dan", orderReference).getFirst().refunded())
                                .isEqualByComparingTo("0");
        }

        @Test
        void unexpectedErrorsAreNotShownToTheAi() throws Exception {
                // PostgreSQL refuses this character, which causes a database error
                callTool("dan", "find_payments", "{\"orderReference\": \"\\u0000\"}")
                                .andExpect(jsonPath("$.result.isError").value(true))
                                .andExpect(content().string(containsString("Something went wrong")))
                                .andExpect(content().string(not(containsString("SQL"))));
        }

        @Test
        void aBadPaymentIdGetsAMessageTheAiCanUse() throws Exception {
                for (String tool : List.of("get_timeline", "request_refund")) {
                        callTool("dan", tool, """
                                        {"paymentId": "order-1004", "amount": 35.00, "reason": "Charged twice"}""")
                                        .andExpect(jsonPath("$.result.isError").value(true))
                                        .andExpect(content().string(containsString("Use the paymentId from find_payments")))
                                        .andExpect(content().string(not(containsString("java"))));
                }
        }

        @Test
        void staffCannotUseTheCustomerTools() throws Exception {
                send("sam", "find_payments", "{}").andExpect(status().isForbidden());
        }

        private ResultActions callTool(String user, String tool, String arguments) throws Exception {
                return send(user, tool, arguments).andExpect(status().isOk());
        }

        private ResultActions send(String user, String tool, String arguments) throws Exception {
                return mockMvc.perform(post("/mcp")
                                .with(httpBasic(user, "local-only"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                                .content("""
                                                {"jsonrpc": "2.0", "id": 1, "method": "tools/call", "params": {"name": "%s", "arguments": %s}}
                                                """.formatted(tool, arguments)));
        }

}