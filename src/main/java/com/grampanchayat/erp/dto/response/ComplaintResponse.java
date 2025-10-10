package com.grampanchayat.erp.dto.response;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class ComplaintResponse {
    // Getters and setters
    private Long id;
    private String complaintNumber;
    private String title;
    private String status;
    private String createdAt;

}
