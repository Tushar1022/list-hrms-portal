package com.grampanchayat.erp.service.Impl;

import com.grampanchayat.erp.dto.request.LoginRequest;
import com.grampanchayat.erp.dto.request.RegisterRequest;
import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.dto.response.JwtResponse;
import com.grampanchayat.erp.entity.*;
import com.grampanchayat.erp.repository.RoleRepository;
import com.grampanchayat.erp.repository.UserRepository;
import com.grampanchayat.erp.repository.VillageRepository;
import com.grampanchayat.erp.security.JwtUtils;
import com.grampanchayat.erp.security.UserDetailsImpl;
import com.grampanchayat.erp.service.AuthService;
import com.grampanchayat.erp.service.OtpService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class AuthServiceImpl implements AuthService {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private VillageRepository villageRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private OtpService otpService;

    @Override
    public ApiResponse registerUser(RegisterRequest request) {
        // Check if user already exists
        if (userRepository.existsByAadhaarNumber(request.getAadhaarNumber())) {
            return ApiResponse.error("User already registered with this Aadhaar number");
        }

        if (userRepository.existsByMobileNumber(request.getMobileNumber())) {
            return ApiResponse.error("Mobile number already registered");
        }

        // Create new user
        User user = new User();
        user.setAadhaarNumber(request.getAadhaarNumber());
        user.setMobileNumber(request.getMobileNumber());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setFullName(request.getFullName());
        user.setDateOfBirth(LocalDate.from(request.getDateOfBirth()));
        user.setGender(request.getGender());
        user.setAddress(request.getAddress());

        // Set village if provided
        if (request.getVillageId() != null) {
            Village village = villageRepository.findById(request.getVillageId())
                    .orElseThrow(() -> new RuntimeException("Village not found"));
            user.setVillage(village);
        }

        // Assign RESIDENT role by default
        Role residentRole = roleRepository.findByName(ERole.ROLE_RESIDENT)
                .orElseThrow(() -> new RuntimeException("Error: Role is not found."));
        user.getRoles().add(residentRole);

        userRepository.save(user);

        // Send OTP for verification
        otpService.sendOtp(user.getMobileNumber(), OtpType.REGISTRATION);

        return ApiResponse.success("Registration successful. OTP sent to mobile.");
    }

    @Override
    public JwtResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getAadhaarNumber(), request.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = String.valueOf(jwtUtils.validateJwtToken(String.valueOf(authentication)));

        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        List<String> roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());

        return new JwtResponse(jwt, userDetails.getId(), userDetails.getUsername(),
                userDetails.getMobileNumber(), userDetails.getEmail(), roles);
    }

    @Override
    public ApiResponse verifyOtp(String mobileNumber, String otpCode, String otpType) {
        OtpType type = OtpType.valueOf(otpType.toUpperCase());
        boolean isValid = otpService.verifyOtp(mobileNumber, otpCode, type);

        if (isValid) {
            if (type == OtpType.REGISTRATION) {
                // Mark user as verified
                User user = userRepository.findByMobileNumber(mobileNumber)
                        .orElseThrow(() -> new RuntimeException("User not found"));
                user.setIsVerified(true);
                userRepository.save(user);
            }
            return ApiResponse.success("OTP verified successfully");
        } else {
            return ApiResponse.error("Invalid OTP");
        }
    }

    @Override
    public ApiResponse sendOtp(String mobileNumber, String otpType) {
        try {
            OtpType type = OtpType.valueOf(otpType.toUpperCase());
            otpService.sendOtp(mobileNumber, type);
            return ApiResponse.success("OTP sent successfully");
        } catch (Exception e) {
            return ApiResponse.error("Failed to send OTP: " + e.getMessage());
        }
    }

    @Override
    public ApiResponse refreshToken(String refreshToken) {
        // Implementation for token refresh
        return ApiResponse.error("Token refresh not implemented");
    }

    @Override
    public ApiResponse logout(Long userId) {
        // Implementation for logout (if using blacklist, etc.)
        return ApiResponse.success("Logged out successfully");
    }
}