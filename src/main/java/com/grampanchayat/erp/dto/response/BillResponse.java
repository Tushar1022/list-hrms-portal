package com.grampanchayat.erp.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
public class BillResponse {
    // Getters and setters
    private Long id;
    private String billNumber;
    private BigDecimal amount;
    private String status;
    private String dueDate;

}
