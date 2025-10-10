package com.grampanchayat.erp.service;

import com.grampanchayat.erp.dto.AuthDTOs;
import com.grampanchayat.erp.dto.request.LoginRequest;
import com.grampanchayat.erp.dto.request.RegisterRequest;
import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.dto.response.JwtResponse;

public interface AuthService {
    ApiResponse registerUser(RegisterRequest registerRequest);
    JwtResponse login(LoginRequest loginRequest);
    ApiResponse verifyOtp(String mobileNumber, String otpCode, String otpType);
    ApiResponse sendOtp(String mobileNumber, String otpType);
    ApiResponse refreshToken(String refreshToken);
    ApiResponse logout(Long userId);

}