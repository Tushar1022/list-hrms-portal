package com.grampanchayat.erp.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Set;

public class UserDTOs {

    @Setter
    @Getter
    public static class UserResponse {
        private Long id;
        private String aadhaarNumber;
        private String mobileNumber;
        private String email;
        private String fullName;
        private String dateOfBirth;
        private String gender;
        private String address;
        private Long villageId;
        private String villageName;
        private Boolean isVerified;
        private Boolean isActive;
        private Set<String> roles;
        private LocalDateTime createdAt;

        // Constructors, Getters and Setters
        public UserResponse() {}

    }

    public static class UpdateProfileRequest {
        private String email;
        private String fullName;
        private String dateOfBirth;
        private String gender;
        private String address;
        private Long villageId;

        // Getters and Setters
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
    }
}