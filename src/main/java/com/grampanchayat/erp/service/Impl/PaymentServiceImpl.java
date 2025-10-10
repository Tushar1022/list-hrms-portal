package com.grampanchayat.erp.service.Impl;

import com.grampanchayat.erp.dto.response.PaymentResponse;
import com.grampanchayat.erp.entity.Bill;
import com.grampanchayat.erp.entity.Payment;
import com.grampanchayat.erp.entity.PaymentStatus;
import com.grampanchayat.erp.entity.User;
import com.grampanchayat.erp.repository.BillRepository;
import com.grampanchayat.erp.repository.PaymentRepository;
import com.grampanchayat.erp.repository.UserRepository;
import com.grampanchayat.erp.service.PaymentService;
import com.grampanchayat.erp.util.EmailService;
import com.grampanchayat.erp.util.SmsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentServiceImpl implements PaymentService {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private BillRepository billRepository;

    @Autowired
    private UserRepository userRepository;

    @Value("${app.payment.razorpay.key-id:test_key}")
    private String razorpayKeyId;

    @Override
    public PaymentResponse initiatePayment(Long billId, Long userId) {
        Bill bill = billRepository.findByIdAndUserId(billId, userId)
                .orElseThrow(() -> new RuntimeException("Bill not found or does not belong to user"));

        if (bill.getStatus() == com.grampanchayat.erp.entity.BillStatus.PAID) {
            throw new RuntimeException("Bill already paid");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Create payment record
        Payment payment = new Payment();
        payment.setBill(bill);
        payment.setUser(user);
        payment.setAmount(bill.getAmount());
        payment.setStatus(PaymentStatus.PENDING);
        payment.setTransactionId(generateTransactionId());

        Payment savedPayment = paymentRepository.save(payment);

        // In a real implementation, integrate with Razorpay API
        String orderId = "order_" + UUID.randomUUID().toString();

        return new PaymentResponse(
                orderId,
                razorpayKeyId,
                bill.getAmount(),
                "INR",
                bill.getBillNumber()
        );
    }

    @Override
    public Payment handlePaymentCallback(String orderId, String paymentId, String signature) {
        // Find payment by order ID (in real implementation, you'd use a different identifier)
        Payment payment = paymentRepository.findByTransactionId(orderId)
                .orElseThrow(() -> new RuntimeException("Payment not found"));

        // Verify payment signature (in real implementation)
        // boolean isValidSignature = verifySignature(orderId, paymentId, signature);
        boolean isValidSignature = true; // For demo purposes

        if (isValidSignature) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setPaymentDate(LocalDateTime.now());
            payment.setTransactionId(paymentId);
            payment.setPaymentMethod("RAZORPAY");

            // Update bill status
            Bill bill = payment.getBill();
            bill.setStatus(com.grampanchayat.erp.entity.BillStatus.PAID);
            billRepository.save(bill);

            // Send payment confirmation (email/SMS)
            sendPaymentConfirmation(payment);
        } else {
            payment.setStatus(PaymentStatus.FAILED);
        }

        return paymentRepository.save(payment);
    }

    @Override
    public List<Payment> getPaymentHistoryByUser(Long userId) {
        return paymentRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Override
    public Payment getPaymentById(Long paymentId) {
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> new RuntimeException("Payment not found"));
    }

    @Override
    public Payment getPaymentByTransactionId(String transactionId) {
        return paymentRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new RuntimeException("Payment not found"));
    }

    private String generateTransactionId() {
        return "TXN_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void sendPaymentConfirmation(Payment payment) {
        User user = payment.getUser();
        Bill bill = payment.getBill();

        // Send email confirmation
        if (user.getEmail() != null && !user.getEmail().isEmpty()) {
            EmailService.sendPaymentConfirmation(
                    user.getEmail(),
                    bill.getBillNumber(),
                    payment.getAmount().toString(),
                    user.getFullName()
            );
        }

        // Send SMS confirmation
        String smsMessage = "Payment of ₹" + payment.getAmount() + " for Bill " +
                bill.getBillNumber() + " is successful. Thank you!";
       SmsService.sendSms(user.getMobileNumber(), smsMessage);
    }
}