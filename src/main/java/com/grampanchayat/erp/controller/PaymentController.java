package com.grampanchayat.erp.controller;

import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.dto.response.PaymentResponse;
import com.grampanchayat.erp.entity.Payment;
import com.grampanchayat.erp.service.PaymentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@CrossOrigin(origins = "*", maxAge = 3600)
public class PaymentController {

    @Autowired
    private PaymentService paymentService;

    @PostMapping("/initiate")
    public ResponseEntity<PaymentResponse> initiatePayment(@RequestParam Long billId,
                                                           @RequestParam Long userId) {
        PaymentResponse response = paymentService.initiatePayment(billId, userId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/callback")
    public ResponseEntity<ApiResponse> handlePaymentCallback(
            @RequestParam String orderId,
            @RequestParam String paymentId,
            @RequestParam String signature) {

        Payment payment = paymentService.handlePaymentCallback(orderId, paymentId, signature);

        if (payment.getStatus() == com.grampanchayat.erp.entity.PaymentStatus.SUCCESS) {
            return ResponseEntity.ok(ApiResponse.success("Payment successful"));
        } else {
            return ResponseEntity.ok(ApiResponse.error("Payment failed"));
        }
    }

    @GetMapping("/history")
    public ResponseEntity<List<Payment>> getPaymentHistory(@RequestParam Long userId) {
        List<Payment> payments = paymentService.getPaymentHistoryByUser(userId);
        return ResponseEntity.ok(payments);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Payment> getPaymentById(@PathVariable Long id) {
        Payment payment = paymentService.getPaymentById(id);
        return ResponseEntity.ok(payment);
    }

    @GetMapping("/transaction/{transactionId}")
    public ResponseEntity<Payment> getPaymentByTransactionId(@PathVariable String transactionId) {
        Payment payment = paymentService.getPaymentByTransactionId(transactionId);
        return ResponseEntity.ok(payment);
    }
}