package com.securefintech.controller;

import com.securefintech.model.PaymentRequest;
import com.securefintech.model.PaymentResponse;
import com.securefintech.security.JwtService;
import com.securefintech.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class PaymentController {

    private final PaymentService paymentService;
    private final JwtService jwtService;

    /**
     * Issues a JWT token for a given merchant ID (demo endpoint — add auth in production).
     */
    @PostMapping("/auth/token")
    public ResponseEntity<Map<String, String>> getToken(@RequestParam String merchantId) {
        String token = jwtService.generateToken(merchantId);
        return ResponseEntity.ok(Map.of("token", token));
    }

    /**
     * Processes a payment. Requires a valid Bearer JWT token.
     */
    @PostMapping("/payments")
    public ResponseEntity<PaymentResponse> processPayment(
            @Valid @RequestBody PaymentRequest request,
            @AuthenticationPrincipal String merchantId) {

        log.info("Payment request received: merchant={}, amount={} {}, idempotencyKey={}",
                merchantId, request.getAmount(), request.getCurrency(), request.getIdempotencyKey());

        PaymentResponse response = paymentService.processPayment(request);
        return ResponseEntity.ok(response);
    }
}
