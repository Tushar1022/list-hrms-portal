package com.grampanchayat.erp.util;

import org.springframework.stereotype.Service;

@Service
public class SmsService {

    public static void sendSms(String mobileNumber, String message) {
        // In a real implementation, integrate with SMS gateway like:
        // - Twilio
        // - MSG91
        // - Fast2SMS
        // For now, we'll just log the message

        System.out.println("SMS to " + mobileNumber + ": " + message);

        // Example integration with a hypothetical SMS service:
        /*
        try {
            // This is a placeholder for actual SMS integration
            // You would typically use an HTTP client to call the SMS provider's API
            System.out.println("Sending SMS to " + mobileNumber + ": " + message);
        } catch (Exception e) {
            System.err.println("Failed to send SMS: " + e.getMessage());
        }
        */
    }

    public void sendOtpSms(String mobileNumber, String otp) {
        String message = "Your OTP for Gram Panchayat ERP is: " + otp + ". Valid for 10 minutes.";
        sendSms(mobileNumber, message);
    }

    public void sendPaymentConfirmationSms(String mobileNumber, String billNumber, String amount) {
        String message = "Payment of ₹" + amount + " for Bill " + billNumber + " is successful. Thank you!";
        sendSms(mobileNumber, message);
    }
}