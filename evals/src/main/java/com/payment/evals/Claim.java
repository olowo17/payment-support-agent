package com.payment.evals;

import java.math.BigDecimal;
import java.util.UUID;

public record Claim(UUID paymentId, BigDecimal amount) {
}
