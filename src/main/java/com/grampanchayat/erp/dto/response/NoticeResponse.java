package com.grampanchayat.erp.dto.response;

import lombok.Getter;
import lombok.Setter;

// Simplified response classes for dashboard
@Setter
@Getter
public class NoticeResponse {
    // Getters and setters
    private Long id;
    private String title;
    private String noticeType;
    private String createdAt;

}
