//package com.grampanchayat.erp.service.Impl;
//
//import com.grampanchayat.erp.entity.OtpCode;
//import com.grampanchayat.erp.entity.OtpType;
//import com.grampanchayat.erp.entity.User;
//import com.grampanchayat.erp.repository.OtpRepository;
//import com.grampanchayat.erp.repository.UserRepository;
//import com.grampanchayat.erp.service.OtpService;
//import com.grampanchayat.erp.util.SmsService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.scheduling.annotation.Scheduled;
//import org.springframework.stereotype.Service;
//
//import java.time.LocalDateTime;
//import java.util.Random;
//
//@Service
//public class OtpServiceImpl implements OtpService {
//
//    @Autowired
//    private OtpRepository otpRepository;
//
//    @Autowired
//    private UserRepository userRepository;
//
//    @Autowired
//    private SmsService smsService;
//
//    private static final int OTP_LENGTH = 6;
//    private static final int OTP_EXPIRY_MINUTES = 10;
//    private static final int MAX_OTP_ATTEMPTS = 5;
//
//    @Override
//    public String generateOtp() {
//        Random random = new Random();
//        StringBuilder otp = new StringBuilder();
//        for (int i = 0; i < OTP_LENGTH; i++) {
//            otp.append(random.nextInt(10));
//        }
//        return otp.toString();
//    }
//
//    @Override
//    public void sendOtp(String mobileNumber, OtpType otpType) {
//        // Check rate limiting
//        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
//        Long recentAttempts = otpRepository.countByMobileNumberAndCreatedAtAfter(mobileNumber, oneHourAgo);
//
//        if (recentAttempts >= MAX_OTP_ATTEMPTS) {
//            throw new RuntimeException("Too many OTP attempts. Please try again later.");
//        }
//
//        // Generate OTP
//        String otpCode = generateOtp();
//        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES);
//
//        // Get user if exists
//        User user = userRepository.findByMobileNumber(mobileNumber).orElse(null);
//
//        // Save OTP
//        OtpCode otp = new OtpCode();
//        otp.setUser(user);
//        otp.setOtpCode(otpCode);
//        otp.setOtpType(otpType);
//        otp.setMobileNumber(mobileNumber);
//        otp.setExpiresAt(expiresAt);
//        otp.setIsUsed(false);
//
//        otpRepository.save(otp);
//
//        // Send SMS (in real implementation, integrate with SMS gateway)
//        String message = "Your OTP for Gram Panchayat ERP is: " + otpCode + ". Valid for " + OTP_EXPIRY_MINUTES + " minutes.";
//        smsService.sendSms(mobileNumber, message);
//    }
//
//    @Override
//    public boolean verifyOtp(String mobileNumber, String otpCode, OtpType otpType) {
//        LocalDateTime now = LocalDateTime.now();
//
//        OtpCode otp = otpRepository.findByMobileNumberAndOtpCodeAndOtpTypeAndIsUsedFalseAndExpiresAtAfter(
//                mobileNumber, otpCode, otpType, now).orElse(null);
//
//        if (otp != null) {
//            // Mark OTP as used
//            otp.setIsUsed(true);
//            otpRepository.save(otp);
//
//            // Mark all previous OTPs as used
//            otpRepository.markAllAsUsed(mobileNumber, otpType);
//            return true;
//        }
//        return false;
//    }
//
//    @Override
//    @Scheduled(fixedRate = 300000) // Run every 5 minutes
//    public void cleanupExpiredOtps() {
//        LocalDateTime now = LocalDateTime.now();
//        // Implementation to delete expired OTPs
//        // This would typically use a custom query to delete expired records
//    }
//}

package com.grampanchayat.erp.service.Impl;

import com.grampanchayat.erp.entity.OtpCode;
import com.grampanchayat.erp.entity.OtpType;
import com.grampanchayat.erp.entity.User;
import com.grampanchayat.erp.repository.OtpRepository;
import com.grampanchayat.erp.repository.UserRepository;
import com.grampanchayat.erp.service.OtpService;
import com.grampanchayat.erp.util.EmailService;
import com.grampanchayat.erp.util.SmsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Random;

@Service
public class OtpServiceImpl implements OtpService {

    @Autowired
    private OtpRepository otpRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SmsService smsService;

    @Autowired
    private EmailService emailService;

    private static final int OTP_LENGTH = 6;
    private static final int OTP_EXPIRY_MINUTES = 10;
    private static final int MAX_OTP_ATTEMPTS = 5;

    @Override
    public String generateOtp() {
        Random random = new Random();
        StringBuilder otp = new StringBuilder();
        for (int i = 0; i < OTP_LENGTH; i++) {
            otp.append(random.nextInt(10));
        }
        return otp.toString();
    }

    @Override
    public void sendOtp(String mobileNumber, OtpType otpType) {
        // Check rate limiting
        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
        Long recentAttempts = otpRepository.countByMobileNumberAndCreatedAtAfter(mobileNumber, oneHourAgo);

        if (recentAttempts >= MAX_OTP_ATTEMPTS) {
            throw new RuntimeException("Too many OTP attempts. Please try again later.");
        }

        // Generate OTP
        String otpCode = generateOtp();
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES);

        // Get user if exists
        User user = userRepository.findByMobileNumber(mobileNumber).orElse(null);

        // Save OTP
        OtpCode otp = new OtpCode();
        otp.setUser(user);
        otp.setOtpCode(otpCode);
        otp.setOtpType(otpType);
        otp.setMobileNumber(mobileNumber);
        otp.setExpiresAt(expiresAt);
        otp.setIsUsed(false);

        otpRepository.save(otp);

        // Send SMS
        String smsMessage = "Your OTP for Gram Panchayat ERP is: " + otpCode + ". Valid for " + OTP_EXPIRY_MINUTES + " minutes.";
        smsService.sendSms(mobileNumber, smsMessage);

        // Send Email if user exists and has email
        if (user != null && user.getEmail() != null && !user.getEmail().isEmpty()) {
            String purpose = getOtpPurpose(otpType);
            emailService.sendOtpEmail(user.getEmail(), otpCode, purpose);
        }
    }

    @Override
    public boolean verifyOtp(String mobileNumber, String otpCode, OtpType otpType) {
        LocalDateTime now = LocalDateTime.now();

        OtpCode otp = otpRepository.findByMobileNumberAndOtpCodeAndOtpTypeAndIsUsedFalseAndExpiresAtAfter(
                mobileNumber, otpCode, otpType, now).orElse(null);

        if (otp != null) {
            // Mark OTP as used
            otp.setIsUsed(true);
            otpRepository.save(otp);

            // Mark all previous OTPs as used
            otpRepository.markAllAsUsed(mobileNumber, otpType);
            return true;
        }
        return false;
    }

    @Override
    @Scheduled(fixedRate = 300000) // Run every 5 minutes
    public void cleanupExpiredOtps() {
        LocalDateTime now = LocalDateTime.now();
        // In a production environment, you would add a query to delete expired OTPs
        System.out.println("OTP cleanup executed at: " + now);
    }

    private String getOtpPurpose(OtpType otpType) {
        switch (otpType) {
            case REGISTRATION:
                return "Registration";
            case LOGIN:
                return "Login";
            case RESET_PASSWORD:
                return "Password Reset";
            default:
                return "Verification";
        }
    }
}