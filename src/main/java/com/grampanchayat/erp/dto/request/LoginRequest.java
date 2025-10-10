package com.grampanchayat.erp.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class LoginRequest {
    // Getters and setters
    @NotBlank
    private String aadhaarNumber;

    @NotBlank
    private String password;

    // Default constructor
    public LoginRequest() {}

    public LoginRequest(String aadhaarNumber, String password) {
        this.aadhaarNumber = aadhaarNumber;
        this.password = password;
    }

}