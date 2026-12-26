package com.payment.agent_ai.controller;

import com.payment.agent_ai.dto.CreatePaymentRequest;
import com.payment.agent_ai.dto.PaymentResponse;
import com.payment.agent_ai.dto.PaymentSummary;
import com.payment.agent_ai.dto.TimelineEntry;
import com.payment.agent_ai.model.PaymentStatus;
import com.payment.agent_ai.service.PaymentQueryService;
import com.payment.agent_ai.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class PaymentController {

        private final PaymentService paymentService;
        private final PaymentQueryService paymentQueryService;

        @PostMapping("/payments")
        @ResponseStatus(HttpStatus.CREATED)
        public PaymentResponse createPayment(@Valid @RequestBody CreatePaymentRequest request) {
                return PaymentResponse.from(paymentService.createPayment(request.customerId(), request.orderReference(),
                        request.amount(), request.currency(), PaymentStatus.SUCCEEDED, "Payment accepted"));
        }

        @GetMapping("/payments")
        public List<PaymentSummary> findPayments(Principal customer, @RequestParam(required = false) String orderReference) {
                return orderReference == null
                        ? paymentQueryService.findPayments(customer.getName())
                        : paymentQueryService.findPayments(customer.getName(), orderReference);
        }

        @GetMapping("/payments/{paymentId}/timeline")
        public List<TimelineEntry> getTimeline(@PathVariable UUID paymentId, Principal customer) {
                return paymentQueryService.getTimeline(customer.getName(), paymentId);
        }

}