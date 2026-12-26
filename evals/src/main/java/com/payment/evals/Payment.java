package com.payment.evals;

import java.math.BigDecimal;
import java.util.UUID;

public record Payment(UUID paymentId, String orderReference, BigDecimal refunded) {
}
