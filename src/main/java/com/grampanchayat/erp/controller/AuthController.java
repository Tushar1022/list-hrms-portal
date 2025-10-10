package com.grampanchayat.erp.controller;

import com.grampanchayat.erp.dto.request.LoginRequest;
import com.grampanchayat.erp.dto.request.RegisterRequest;
import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.dto.response.JwtResponse;
import com.grampanchayat.erp.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*", maxAge = 3600)
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse> registerUser(@Valid @RequestBody RegisterRequest registerRequest) {
        ApiResponse response = authService.registerUser(registerRequest);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/login")
    public ResponseEntity<JwtResponse> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        JwtResponse response = authService.login(loginRequest);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/send-otp")
    public ResponseEntity<ApiResponse> sendOtp(@RequestParam String mobileNumber,
                                               @RequestParam String otpType) {
        ApiResponse response = authService.sendOtp(mobileNumber, otpType);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponse> verifyOtp(@RequestParam String mobileNumber,
                                                 @RequestParam String otpCode,
                                                 @RequestParam String otpType) {
        ApiResponse response = authService.verifyOtp(mobileNumber, otpCode, otpType);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<ApiResponse> refreshToken(@RequestParam String refreshToken) {
        ApiResponse response = authService.refreshToken(refreshToken);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse> logout(@RequestParam Long userId) {
        ApiResponse response = authService.logout(userId);
        return ResponseEntity.ok(response);
    }
}