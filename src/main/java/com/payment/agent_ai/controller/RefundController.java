package com.payment.agent_ai.controller;

import com.payment.agent_ai.dto.RefundRequest;
import com.payment.agent_ai.dto.RefundResponse;
import com.payment.agent_ai.service.RefundResult;
import com.payment.agent_ai.service.RefundService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class RefundController {

        private final RefundService refundService;

        @PostMapping("/payments/{paymentId}/refunds")
        public ResponseEntity<RefundResponse> refund(
                        @PathVariable UUID paymentId,
                        @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 255) String idempotencyKey,
                        @Valid @RequestBody RefundRequest request) {
                RefundResult result = refundService.refund(paymentId, idempotencyKey, request.amount());
                HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
                return ResponseEntity.status(status).body(RefundResponse.from(result.refund()));
        }

}
