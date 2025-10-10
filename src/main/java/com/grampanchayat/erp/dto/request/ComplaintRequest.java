package com.grampanchayat.erp.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class ComplaintRequest {
    // Getters and setters
    @NotNull
    private Long categoryId;

    @NotBlank
    private String title;

    @NotBlank
    private String description;

    private String location;
    private String priority; // LOW, MEDIUM, HIGH, URGENT

    // Default constructor
    public ComplaintRequest() {}

}