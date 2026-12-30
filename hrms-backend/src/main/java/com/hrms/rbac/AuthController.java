package com.hrms.rbac;

import com.hrms.common.ApiResponse;
import com.hrms.rbac.dto.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final com.hrms.audit.AuditService auditService;

    public AuthController(AuthService authService, com.hrms.audit.AuditService auditService) {
        this.authService = authService;
        this.auditService = auditService;
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok("Sign-in successful", authService.login(request));
    }

    @PostMapping("/mfa/verify")
    public ApiResponse<AuthResponse> verifyMfa(@RequestBody Map<String, String> body) {
        return ApiResponse.ok("MFA verified", authService.verifyMfa(body.get("username"), body.get("code")));
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me() {
        return ApiResponse.ok(authService.me());
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        authService.changePassword(com.hrms.security.UserDetailsServiceImpl.current().getId(), request);
        return ApiResponse.ok("Password changed successfully", null);
    }

    @PostMapping("/forgot-password")
    public ApiResponse<Map<String, Object>> forgotPassword(@RequestBody Map<String, String> body) {
        return authService.forgotPassword(body.get("username"));
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        authService.resetPassword(request);
        return ApiResponse.ok("Password reset successfully", null);
    }

    @PostMapping("/mfa/toggle")
    public ApiResponse<Void> toggleMfa(@RequestBody Map<String, Boolean> body) {
        authService.toggleMfa(com.hrms.security.UserDetailsServiceImpl.current().getId(),
                Boolean.TRUE.equals(body.get("enabled")));
        return ApiResponse.ok("MFA preference updated", null);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        authService.logout(com.hrms.security.UserDetailsServiceImpl.current(), authHeader);
        return ApiResponse.ok("Signed out", null);
    }
}
