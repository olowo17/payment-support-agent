package com.payment.agent_ai.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.payment.agent_ai.TestContainersConfiguration;
import com.payment.agent_ai.dto.TimelineEntry;
import com.payment.agent_ai.model.PaymentEventType;
import com.payment.agent_ai.service.PaymentQueryService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("seed")
@Import(TestContainersConfiguration.class)
class SeedDataTest {

        @Autowired
        private SeedData seedData;

        @Autowired
        private PaymentQueryService paymentQueryService;

        @Test
        void seedingAgainAddsNothing() {
                seedData.run(null);

                assertThat(paymentQueryService.findPayments("dan", "order-1004")).hasSize(2);
        }

        @Test
        void chloesTimelineShowsTheRefundAndTheRefusal() {
                UUID paymentId = paymentQueryService.findPayments("chloe").getFirst().paymentId();

                assertThat(paymentQueryService.getTimeline("chloe", paymentId))
                                .extracting(TimelineEntry::type)
                                .containsExactly(PaymentEventType.PAYMENT_SUCCEEDED, PaymentEventType.REFUND_SUCCEEDED,
                                                PaymentEventType.REFUND_REFUSED);
        }

}
