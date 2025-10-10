package com.grampanchayat.erp.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
public class BillGenerateRequest {
    // Getters and setters
    @NotNull
    private Long userId;

    @NotNull
    private Long propertyId;

    @NotNull
    private Long taxTypeId;

    @NotNull
    @Positive
    private BigDecimal amount;

    private String description;

    // Default constructor
    public BillGenerateRequest() {}

}