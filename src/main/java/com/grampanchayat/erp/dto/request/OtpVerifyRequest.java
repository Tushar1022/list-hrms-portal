package com.grampanchayat.erp.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class OtpVerifyRequest {
    @NotBlank
    private String mobileNumber;

    @NotBlank
    private String otpCode;

    private String otpType; // REGISTRATION, LOGIN, RESET_PASSWORD

    // Default constructor
    public OtpVerifyRequest() {}

    public OtpVerifyRequest(String mobileNumber, String otpCode, String otpType) {
        this.mobileNumber = mobileNumber;
        this.otpCode = otpCode;
        this.otpType = otpType;
    }

    // Getters and setters
    public String getMobileNumber() { return mobileNumber; }
    public void setMobileNumber(String mobileNumber) { this.mobileNumber = mobileNumber; }

    public String getOtpCode() { return otpCode; }
    public void setOtpCode(String otpCode) { this.otpCode = otpCode; }

    public String getOtpType() { return otpType; }
    public void setOtpType(String otpType) { this.otpType = otpType; }
}