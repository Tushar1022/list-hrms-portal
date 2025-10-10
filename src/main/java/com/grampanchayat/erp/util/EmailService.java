//package com.grampanchayat.erp.service;
//
//
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.mail.SimpleMailMessage;
//import org.springframework.mail.javamail.JavaMailSender;
//import org.springframework.stereotype.Service;
//
//@Service
//public class EmailService {
//
//    @Autowired
//    private JavaMailSender mailSender;
//
//    public void sendOtpEmail(String toEmail, String otp, String otpType) {
//        SimpleMailMessage message = new SimpleMailMessage();
//        message.setTo(toEmail);
//        message.setSubject("OTP for " + otpType + " - Kusumba Gram Panchayat");
//
//        String emailContent = String.format(
//                "Dear User,\n\n" +
//                        "Your OTP for %s is: %s\n\n" +
//                        "This OTP is valid for 5 minutes.\n\n" +
//                        "Regards,\nKusumba Gram Panchayat Team",
//                otpType.toLowerCase(), otp
//        );
//
//        message.setText(emailContent);
//
//        try {
//            mailSender.send(message);
//        } catch (Exception e) {
//            // Log email sending failure
//            System.err.println("Failed to send email: " + e.getMessage());
//        }
//    }
//
//    public void sendBillNotification(String toEmail, String billNumber, Double amount) {
//        SimpleMailMessage message = new SimpleMailMessage();
//        message.setTo(toEmail);
//        message.setSubject("New Bill Generated - Gram Panchayat");
//
//        String emailContent = String.format(
//                "Dear Resident,\n\n" +
//                        "A new bill has been generated for you.\n\n" +
//                        "Bill Number: %s\n" +
//                        "Amount: ₹%.2f\n\n" +
//                        "Please log in to your account to view details and make payment.\n\n" +
//                        "Regards,\nGram Panchayat Team",
//                billNumber, amount
//        );
//
//        message.setText(emailContent);
//
//        try {
//            mailSender.send(message);
//        } catch (Exception e) {
//            // Log email sending failure
//            System.err.println("Failed to send email: " + e.getMessage());
//        }
//    }
//}

package com.grampanchayat.erp.util;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Service
public class EmailService {

    @Autowired
    private static JavaMailSender mailSender;

    public void sendOtpEmail(String toEmail, String otp, String purpose) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("OTP for " + purpose + " - Gram Panchayat ERP");
        message.setText("Your OTP for " + purpose + " is: " + otp + "\n\nThis OTP is valid for 10 minutes.");

        try {
            mailSender.send(message);
            System.out.println("OTP email sent successfully to: " + toEmail);
        } catch (Exception e) {
            System.err.println("Failed to send OTP email: " + e.getMessage());
        }
    }

    public static void sendPaymentConfirmation(String toEmail, String billNumber, String amount, String userName) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);

            helper.setTo(toEmail);
            helper.setSubject("Payment Confirmation - Gram Panchayat ERP");

            String htmlContent = """
                <!DOCTYPE html>
                <html>
                <head>
                    <style>
                        body { font-family: Arial, sans-serif; }
                        .container { max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #ddd; }
                        .header { background-color: #4CAF50; color: white; padding: 10px; text-align: center; }
                        .content { padding: 20px; }
                        .footer { text-align: center; margin-top: 20px; color: #666; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h2>Payment Confirmation</h2>
                        </div>
                        <div class="content">
                            <p>Dear %s,</p>
                            <p>Your payment has been successfully processed.</p>
                            <p><strong>Bill Number:</strong> %s</p>
                            <p><strong>Amount Paid:</strong> ₹%s</p>
                            <p><strong>Transaction Date:</strong> %s</p>
                            <p>Thank you for using Gram Panchayat ERP services.</p>
                        </div>
                        <div class="footer">
                            <p>This is an automated email. Please do not reply.</p>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(userName, billNumber, amount, java.time.LocalDateTime.now().toString());

            helper.setText(htmlContent, true);
            mailSender.send(message);
            System.out.println("Payment confirmation email sent successfully to: " + toEmail);
        } catch (MessagingException e) {
            System.err.println("Failed to send payment confirmation email: " + e.getMessage());
            // Fallback to simple email
            sendSimplePaymentConfirmation(toEmail, billNumber, amount, userName);
        }
    }

    private static void sendSimplePaymentConfirmation(String toEmail, String billNumber, String amount, String userName) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("Payment Confirmation - Gram Panchayat ERP");
        message.setText("Dear " + userName + ",\n\n" +
                "Your payment for Bill Number: " + billNumber + " of amount ₹" + amount +
                " has been successfully processed.\n\nThank you for using our services.");

        mailSender.send(message);
    }

    public void sendComplaintStatusUpdate(String toEmail, String complaintNumber, String status, String userName) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("Complaint Status Update - Gram Panchayat ERP");
        message.setText("Dear " + userName + ",\n\n" +
                "Your complaint " + complaintNumber + " status has been updated to: " + status +
                "\n\nThank you for using our services.");

        try {
            mailSender.send(message);
            System.out.println("Complaint status email sent successfully to: " + toEmail);
        } catch (Exception e) {
            System.err.println("Failed to send complaint status email: " + e.getMessage());
        }
    }

    public void sendWelcomeEmail(String toEmail, String userName, String aadhaarNumber) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);

            helper.setTo(toEmail);
            helper.setSubject("Welcome to Gram Panchayat ERP");

            String htmlContent = """
                <!DOCTYPE html>
                <html>
                <head>
                    <style>
                        body { font-family: Arial, sans-serif; }
                        .container { max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #ddd; }
                        .header { background-color: #2196F3; color: white; padding: 10px; text-align: center; }
                        .content { padding: 20px; }
                        .footer { text-align: center; margin-top: 20px; color: #666; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h2>Welcome to Gram Panchayat ERP</h2>
                        </div>
                        <div class="content">
                            <p>Dear %s,</p>
                            <p>Welcome to Gram Panchayat ERP System! Your account has been successfully created.</p>
                            <p><strong>Aadhaar Number:</strong> %s</p>
                            <p>With our system, you can:</p>
                            <ul>
                                <li>View and pay bills online</li>
                                <li>Check government schemes</li>
                                <li>Raise complaints and track their status</li>
                                <li>Receive important notices</li>
                            </ul>
                            <p>We're excited to have you on board!</p>
                        </div>
                        <div class="footer">
                            <p>This is an automated email. Please do not reply.</p>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(userName, aadhaarNumber);

            helper.setText(htmlContent, true);
            mailSender.send(message);
            System.out.println("Welcome email sent successfully to: " + toEmail);
        } catch (MessagingException e) {
            System.err.println("Failed to send welcome email: " + e.getMessage());
        }
    }
}