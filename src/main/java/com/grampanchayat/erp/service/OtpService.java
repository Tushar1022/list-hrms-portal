package com.grampanchayat.erp.service;

import com.grampanchayat.erp.entity.OtpType;

public interface OtpService {
    String generateOtp();
    void sendOtp(String mobileNumber, OtpType otpType);
    boolean verifyOtp(String mobileNumber, String otpCode, OtpType otpType);
    void cleanupExpiredOtps();
}