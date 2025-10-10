package com.grampanchayat.erp.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
public class JwtResponse {
    // Getters and setters
    private String token;
    private String type = "Bearer";
    private Long id;
    private String aadhaarNumber;
    private String mobileNumber;
    private String email;
    private List<String> roles;

    // Constructors
    public JwtResponse() {}

    public JwtResponse(String token, Long id, String aadhaarNumber, String mobileNumber,
                       String email, List<String> roles) {
        this.token = token;
        this.id = id;
        this.aadhaarNumber = aadhaarNumber;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.roles = roles;
    }

}