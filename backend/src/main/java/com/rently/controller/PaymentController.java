package com.rently.controller;

import com.rently.dto.payment.CreateOrderRequest;
import com.rently.dto.payment.PaymentOrderResponse;
import com.rently.dto.payment.PaymentVerifyRequest;
import com.rently.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/v1/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Process Razorpay payments")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/order")
    @Operation(summary = "Create a new Razorpay order for a booking")
    public ResponseEntity<PaymentOrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(paymentService.createOrder(req, userDetails.getUsername()));
    }

    @PostMapping("/verify")
    @Operation(summary = "Verify Razorpay payment signature")
    public ResponseEntity<?> verifyPayment(
            @Valid @RequestBody PaymentVerifyRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        paymentService.verifyPayment(req, userDetails.getUsername());
        return ResponseEntity.ok(Map.of("message", "Payment verified successfully"));
    }
}
