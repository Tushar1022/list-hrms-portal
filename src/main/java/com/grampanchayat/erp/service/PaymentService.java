package com.grampanchayat.erp.service;

import com.grampanchayat.erp.dto.response.PaymentResponse;
import com.grampanchayat.erp.entity.Payment;

import java.util.List;

public interface PaymentService {
    PaymentResponse initiatePayment(Long billId, Long userId);
    Payment handlePaymentCallback(String orderId, String paymentId, String signature);
    List<Payment> getPaymentHistoryByUser(Long userId);
    Payment getPaymentById(Long paymentId);
    Payment getPaymentByTransactionId(String transactionId);
}