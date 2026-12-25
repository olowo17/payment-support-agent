package com.payment.agent_ai.controller;

import com.payment.agent_ai.dto.CreatePaymentRequest;
import com.payment.agent_ai.dto.PaymentResponse;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PaymentController {

        private final PaymentService paymentService;

        @PostMapping("/payments")
        @ResponseStatus(HttpStatus.CREATED)
        public PaymentResponse createPayment(@Valid @RequestBody CreatePaymentRequest request) {
                return PaymentResponse.from(paymentService.createPayment(request.customerId(), request.orderReference(),
                        request.amount(), request.currency(), PaymentStatus.SUCCEEDED, "Payment accepted"));
        }

}