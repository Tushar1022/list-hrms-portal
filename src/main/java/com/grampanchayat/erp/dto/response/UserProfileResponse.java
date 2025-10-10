package com.grampanchayat.erp.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Setter
@Getter
public class UserProfileResponse {
    // Getters and setters
    private Long id;
    private String aadhaarNumber;
    private String mobileNumber;
    private String email;
    private String fullName;
    private LocalDateTime dateOfBirth;
    private String gender;
    private String address;
    private VillageResponse village;
    private Boolean isVerified;
    private List<String> roles;
    private LocalDateTime createdAt;

    // Default constructor
    public UserProfileResponse() {}

    public UserProfileResponse(Long totalUsers, Long residentCount, Long officialCount, Long adminCount) {
    }
}

