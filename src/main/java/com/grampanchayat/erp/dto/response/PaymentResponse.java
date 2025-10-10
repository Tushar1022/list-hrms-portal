package com.grampanchayat.erp.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
public class PaymentResponse {
    // Getters and setters
    private String orderId;
    private String razorpayKeyId;
    private BigDecimal amount;
    private String currency;
    private String billNumber;

    // Default constructor
    public PaymentResponse() {}

    public PaymentResponse(String orderId, String razorpayKeyId, BigDecimal amount,
                           String currency, String billNumber) {
        this.orderId = orderId;
        this.razorpayKeyId = razorpayKeyId;
        this.amount = amount;
        this.currency = currency;
        this.billNumber = billNumber;
    }

}