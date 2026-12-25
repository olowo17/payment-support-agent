package com.payment.agent_ai.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreatePaymentRequest(
                @NotBlank @Size(max = 64) String customerId,
                @NotBlank @Size(max = 64) String orderReference,
                @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
                @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {
}