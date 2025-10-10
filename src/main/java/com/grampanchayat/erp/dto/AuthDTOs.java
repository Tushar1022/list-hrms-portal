package com.grampanchayat.erp.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AuthDTOs {

    public static RegistrationRequest RegistrationRequest;

    public static class SendOtpRequest {
        @NotBlank(message = "Aadhaar number is required")
        @Size(min = 12, max = 12, message = "Aadhaar must be 12 digits")
        private String aadhaarNumber;

        public String getAadhaarNumber() { return aadhaarNumber; }
        public void setAadhaarNumber(String aadhaarNumber) { this.aadhaarNumber = aadhaarNumber; }
    }

    public static class VerifyOtpRequest {
        @NotBlank(message = "Aadhaar number is required")
        private String aadhaarNumber;

        @NotBlank(message = "OTP is required")
        @Size(min = 6, max = 6, message = "OTP must be 6 digits")
        private String otp;

        private String otpType; // REGISTRATION, LOGIN, RESET_PASSWORD

        public String getAadhaarNumber() { return aadhaarNumber; }
        public void setAadhaarNumber(String aadhaarNumber) { this.aadhaarNumber = aadhaarNumber; }

        public String getOtp() { return otp; }
        public void setOtp(String otp) { this.otp = otp; }

        public String getOtpType() { return otpType; }
        public void setOtpType(String otpType) { this.otpType = otpType; }
    }

    public static class RegistrationRequest {
        @NotBlank(message = "Aadhaar number is required")
        private String aadhaarNumber;

        @NotBlank(message = "Mobile number is required")
        private String mobileNumber;

        @Email(message = "Invalid email format")
        private String email;

        @NotBlank(message = "Full name is required")
        private String fullName;

        private String dateOfBirth;
        private String gender;
        private String address;
        private Long villageId;

        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        private String password;

        public String getAadhaarNumber() { return aadhaarNumber; }
        public void setAadhaarNumber(String aadhaarNumber) { this.aadhaarNumber = aadhaarNumber; }

        public String getMobileNumber() { return mobileNumber; }
        public void setMobileNumber(String mobileNumber) { this.mobileNumber = mobileNumber; }

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }

        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }

        public String getDateOfBirth() { return dateOfBirth; }
        public void setDateOfBirth(String dateOfBirth) { this.dateOfBirth = dateOfBirth; }

        public String getGender() { return gender; }
        public void setGender(String gender) { this.gender = gender; }

        public String getAddress() { return address; }
        public void setAddress(String address) { this.address = address; }

        public Long getVillageId() { return villageId; }
        public void setVillageId(Long villageId) { this.villageId = villageId; }

        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    public static class LoginRequest {
        @NotBlank(message = "Aadhaar number is required")
        private String aadhaarNumber;

        @NotBlank(message = "Password is required")
        private String password;

        public String getAadhaarNumber() { return aadhaarNumber; }
        public void setAadhaarNumber(String aadhaarNumber) { this.aadhaarNumber = aadhaarNumber; }

        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    public static class AuthResponse {
        private String token;
        private String type = "Bearer";
        private Long id;
        private String aadhaarNumber;
        private String fullName;
        private String email;
        private String mobileNumber;
        private java.util.Set<String> roles;

        public AuthResponse(String token, Long id, String aadhaarNumber, String fullName,
                            String email, String mobileNumber, java.util.Set<String> roles) {
            this.token = token;
            this.id = id;
            this.aadhaarNumber = aadhaarNumber;
            this.fullName = fullName;
            this.email = email;
            this.mobileNumber = mobileNumber;
            this.roles = roles;
        }

        // Getters and Setters
        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public String getAadhaarNumber() { return aadhaarNumber; }
        public void setAadhaarNumber(String aadhaarNumber) { this.aadhaarNumber = aadhaarNumber; }

        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }

        public String getMobileNumber() { return mobileNumber; }
        public void setMobileNumber(String mobileNumber) { this.mobileNumber = mobileNumber; }

        public java.util.Set<String> getRoles() { return roles; }
        public void setRoles(java.util.Set<String> roles) { this.roles = roles; }
    }
}