package com.hrms.rbac;

import com.hrms.audit.AuditService;
import com.hrms.common.ApiResponse;
import com.hrms.common.BusinessException;
import com.hrms.rbac.dto.*;
import com.hrms.security.JwtUtils;
import com.hrms.security.SecurityEventLogger;
import com.hrms.security.TokenBlacklistService;
import com.hrms.security.UserDetailsServiceImpl;
import com.hrms.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_MINUTES = 30;

    private final AuthenticationManager authenticationManager;
    private final UserAccountRepository userAccountRepository;
    private final AccountTokenRepository accountTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final TokenBlacklistService tokenBlacklistService;
    private final SecurityEventLogger securityEventLogger;
    private final UserDetailsServiceImpl userDetailsService;
    private final AuditService auditService;
    private final boolean mailEnabled;
    private final boolean demoData;

    public AuthService(AuthenticationManager authenticationManager,
                       UserAccountRepository userAccountRepository,
                       AccountTokenRepository accountTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtils jwtUtils,
                       TokenBlacklistService tokenBlacklistService,
                       SecurityEventLogger securityEventLogger,
                       UserDetailsServiceImpl userDetailsService,
                       AuditService auditService,
                       @Value("${app.mail.enabled:false}") boolean mailEnabled,
                       @Value("${app.seed.demo-data:true}") boolean demoData) {
        this.authenticationManager = authenticationManager;
        this.userAccountRepository = userAccountRepository;
        this.accountTokenRepository = accountTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.tokenBlacklistService = tokenBlacklistService;
        this.securityEventLogger = securityEventLogger;
        this.userDetailsService = userDetailsService;
        this.auditService = auditService;
        this.mailEnabled = mailEnabled;
        this.demoData = demoData;
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        UserAccount account = userAccountRepository.findByUsername(request.username())
                .or(() -> userAccountRepository.findByEmailIgnoreCase(request.username()))
                .orElse(null);
        if (account == null || !account.isActive()) {
            securityEventLogger.logAuthFailure(request.username(), "Unknown or inactive account");
            throw new BadCredentialsException("Invalid credentials");
        }
        if (account.getLockedUntil() != null && account.getLockedUntil().isAfter(LocalDateTime.now())) {
            securityEventLogger.logAuthFailure(account.getUsername(), "Account temporarily locked");
            throw new BusinessException("Account is temporarily locked due to repeated failed sign-in attempts.");
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (BadCredentialsException ex) {
            int attempts = account.getFailedLoginAttempts() + 1;
            account.setFailedLoginAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                account.setLockedUntil(LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES));
                securityEventLogger.logAccountLocked(account.getUsername(), attempts);
                auditService.log(account.getId(), "ACCOUNT_LOCKED", "UserAccount", account.getId(),
                        "Account locked for " + LOCKOUT_MINUTES + " minutes after " + attempts + " failed logins");
            }
            userAccountRepository.save(account);
            securityEventLogger.logAuthFailure(account.getUsername(), "Bad credentials (attempt " + attempts + ")");
            auditService.log(account.getId(), "USER_LOGIN_FAILED", "UserAccount", account.getId(),
                    "Failed sign-in attempt #" + attempts, AuditService.currentIp(), AuditService.currentUserAgent());
            throw ex;
        }

        account.setFailedLoginAttempts(0);
        account.setLockedUntil(null);
        account.setLastLoginAt(LocalDateTime.now());
        userAccountRepository.save(account);

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        if (account.isMfaEnabled()) {
            String challenge = generateNumericCode(6);
            AccountToken token = createToken(account.getId(), "MFA", 5);
            token.setToken(challenge);
            accountTokenRepository.save(token);
            if (!mailEnabled && demoData) {
                log.info("MFA demo challenge generated for {}: {}", account.getUsername(), challenge);
            }
            securityEventLogger.logAuthSuccess(account.getUsername(), account.getId(), "PASSWORD_MFA_REQUIRED");
            // Never return the raw MFA code when mail is enabled or outside demo mode
            String demoHint = (!mailEnabled && demoData) ? challenge : null;
            return new AuthResponse(null, account.getId(), account.getEmployeeId(), account.getUsername(),
                    account.getEmail(), account.getFullName(), principal.getRoles(), principal.getPermissions(),
                    true, demoHint);
        }

        securityEventLogger.logAuthSuccess(account.getUsername(), account.getId(), "PASSWORD");
        auditService.log(account.getId(), "USER_LOGIN", "UserAccount", account.getId(),
                "User signed in", AuditService.currentIp(), AuditService.currentUserAgent());
        return buildAuthResponse(account, principal, jwtUtils.generateToken(principal.getUsername(), account.getId()));
    }

    @Transactional
    public AuthResponse verifyMfa(String username, String code) {
        UserAccount account = userAccountRepository.findByUsername(username)
                .or(() -> userAccountRepository.findByEmailIgnoreCase(username))
                .orElseThrow(() -> {
                    securityEventLogger.logAuthFailure(username, "Invalid MFA username");
                    return new BusinessException("Invalid MFA challenge");
                });
        if (account.getLockedUntil() != null && account.getLockedUntil().isAfter(LocalDateTime.now())) {
            throw new BusinessException("Account is temporarily locked.");
        }
        AccountToken token = accountTokenRepository.findByTokenAndType(code, "MFA")
                .filter(t -> t.getUserId().equals(account.getId()) && !t.isUsed() && t.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> {
                    int attempts = account.getFailedLoginAttempts() + 1;
                    account.setFailedLoginAttempts(attempts);
                    if (attempts >= MAX_FAILED_ATTEMPTS) {
                        account.setLockedUntil(LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES));
                        securityEventLogger.logAccountLocked(account.getUsername(), attempts);
                    }
                    userAccountRepository.save(account);
                    securityEventLogger.logAuthFailure(account.getUsername(), "Invalid or expired MFA code");
                    return new BusinessException("Invalid or expired MFA code");
                });
        token.setUsed(true);
        accountTokenRepository.save(token);
        account.setFailedLoginAttempts(0);
        account.setLockedUntil(null);
        account.setLastLoginAt(LocalDateTime.now());
        userAccountRepository.save(account);
        UserPrincipal principal = (UserPrincipal) userDetailsService.loadUserByUsername(account.getUsername());
        securityEventLogger.logAuthSuccess(account.getUsername(), account.getId(), "MFA");
        auditService.log(account.getId(), "MFA_VERIFIED", "UserAccount", account.getId(), "MFA verified");
        return buildAuthResponse(account, principal, jwtUtils.generateToken(principal.getUsername(), account.getId()));
    }

    public void logout(UserPrincipal principal, String authorizationHeader) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String raw = authorizationHeader.substring(7).trim();
            Claims claims = jwtUtils.parseClaimsSafe(raw);
            if (claims != null) {
                Instant exp = claims.getExpiration() != null ? claims.getExpiration().toInstant() : null;
                tokenBlacklistService.revoke(claims.getId(), exp);
            }
        }
        if (principal != null) {
            securityEventLogger.logLogout(principal.getUsername(), principal.getId());
            auditService.log(principal.getId(), "USER_LOGOUT", "UserAccount", principal.getId(), "User signed out");
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> me() {
        UserPrincipal p = UserDetailsServiceImpl.current();
        return Map.of(
                "id", p.getId(),
                "employeeId", p.getEmployeeId() == null ? "" : p.getEmployeeId(),
                "username", p.getUsername(),
                "email", p.getEmail(),
                "fullName", p.getFullName(),
                "roles", p.getRoles(),
                "permissions", p.getPermissions()
        );
    }

    @Transactional
    public void changePassword(Long userId, PasswordChangeRequest request) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("Account not found"));
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            securityEventLogger.logAuthFailure(account.getUsername(), "Incorrect current password on change");
            throw new BusinessException("Current password is incorrect");
        }
        validatePasswordStrength(request.newPassword());
        if (passwordEncoder.matches(request.newPassword(), account.getPasswordHash())) {
            throw new BusinessException("New password must differ from current password");
        }
        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        account.setPasswordChangeRequired(false);
        userAccountRepository.save(account);
        tokenBlacklistService.revokeAllForUser(userId);
        securityEventLogger.logPasswordEvent("PASSWORD_CHANGED", account.getUsername(), userId);
        auditService.log(userId, "PASSWORD_CHANGED", "UserAccount", userId, "User changed own password");
    }

    @Transactional
    public ApiResponse<Map<String, Object>> forgotPassword(String usernameOrEmail) {
        UserAccount account = userAccountRepository.findByUsername(usernameOrEmail)
                .or(() -> userAccountRepository.findByEmailIgnoreCase(usernameOrEmail))
                .orElse(null);
        if (account != null && account.isActive()) {
            AccountToken token = createToken(account.getId(), "PASSWORD_RESET", 60);
            securityEventLogger.logPasswordEvent("PASSWORD_RESET_REQUESTED", account.getUsername(), account.getId());
            if (mailEnabled && account.getEmail() != null) {
                log.info("Password reset email queued for {}", account.getEmail());
            } else if (demoData) {
                log.warn("Password reset token (demo mode) for {}: {}", account.getUsername(), token.getToken());
            }
            auditService.log(account.getId(), "PASSWORD_RESET_REQUESTED", "UserAccount", account.getId(), "Reset requested");
            if (!mailEnabled && demoData) {
                return ApiResponse.ok("Password reset token generated (demo mode).", Map.of("devToken", token.getToken()));
            }
        }
        return ApiResponse.ok("If an active account matches, a password reset link has been sent.", (Map<String, Object>) null);
    }

    @Transactional
    public void resetPassword(PasswordResetRequest request) {
        AccountToken token = accountTokenRepository.findByTokenAndType(request.token(), "PASSWORD_RESET")
                .filter(t -> !t.isUsed() && t.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new BusinessException("Invalid or expired reset token"));
        validatePasswordStrength(request.newPassword());
        UserAccount account = userAccountRepository.findById(token.getUserId())
                .orElseThrow(() -> new BusinessException("Account not found"));
        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        account.setPasswordChangeRequired(false);
        account.setFailedLoginAttempts(0);
        account.setLockedUntil(null);
        userAccountRepository.save(account);
        token.setUsed(true);
        accountTokenRepository.save(token);
        tokenBlacklistService.revokeAllForUser(account.getId());
        securityEventLogger.logPasswordEvent("PASSWORD_RESET_COMPLETED", account.getUsername(), account.getId());
        auditService.log(account.getId(), "PASSWORD_RESET_COMPLETED", "UserAccount", account.getId(), "Password reset completed");
    }

    @Transactional
    public void toggleMfa(Long userId, boolean enabled) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("Account not found"));
        account.setMfaEnabled(enabled);
        userAccountRepository.save(account);
        securityEventLogger.logPasswordEvent(enabled ? "MFA_ENABLED" : "MFA_DISABLED", account.getUsername(), userId);
        auditService.log(userId, enabled ? "MFA_ENABLED" : "MFA_DISABLED", "UserAccount", userId, "MFA setting changed");
    }

    private AuthResponse buildAuthResponse(UserAccount account, UserPrincipal principal, String token) {
        return new AuthResponse(token, account.getId(), account.getEmployeeId(), account.getUsername(),
                account.getEmail(), account.getFullName(), principal.getRoles(), principal.getPermissions(),
                false, null);
    }

    private AccountToken createToken(Long userId, String type, int minutes) {
        AccountToken token = new AccountToken();
        token.setUserId(userId);
        token.setType(type);
        token.setToken(UUID.randomUUID().toString().replace("-", ""));
        token.setExpiresAt(LocalDateTime.now().plusMinutes(minutes));
        return accountTokenRepository.save(token);
    }

    private String generateNumericCode(int digits) {
        int bound = (int) Math.pow(10, digits);
        return String.format("%0" + digits + "d", RANDOM.nextInt(bound));
    }

    private void validatePasswordStrength(String password) {
        if (password == null || password.length() < 8
                || !password.matches(".*[A-Z].*")
                || !password.matches(".*[a-z].*")
                || !password.matches(".*\\d.*")
                || !password.matches(".*[^A-Za-z0-9].*")) {
            throw new BusinessException("Password must be at least 8 characters and include uppercase, lowercase, a number, and a special character.");
        }
    }
}
