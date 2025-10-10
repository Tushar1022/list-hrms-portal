package com.grampanchayat.erp.dto;


import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
@Getter
@Setter
public class NoticeDTOs {

    @Getter
    @Setter
    public static class NoticeRequest {
        @NotBlank(message = "Title is required")
        private String title;

        @NotBlank(message = "Content is required")
        private String content;

        @NotBlank(message = "Notice type is required")
        private String noticeType;

        private String targetAudience = "ALL";
        private Long villageId;
        private LocalDate startDate;
        private LocalDate endDate;

        public void setTitle(String title) { this.title = title; }

        public void setContent(String content) { this.content = content; }

        public void setNoticeType(String noticeType) { this.noticeType = noticeType; }

        public void setTargetAudience(String targetAudience) { this.targetAudience = targetAudience; }

        public void setVillageId(Long villageId) { this.villageId = villageId; }

        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    }

    public static class NoticeResponse {
        private Long id;
        private String title;
        private String content;
        private String noticeType;
        private String targetAudience;
        private Long villageId;
        private String villageName;
        private String createdBy;
        private LocalDate startDate;
        private LocalDate endDate;
        private LocalDateTime createdAt;

        // Getters and Setters
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }

        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }

        public String getNoticeType() { return noticeType; }
        public void setNoticeType(String noticeType) { this.noticeType = noticeType; }

        public String getTargetAudience() { return targetAudience; }
        public void setTargetAudience(String targetAudience) { this.targetAudience = targetAudience; }

        public Long getVillageId() { return villageId; }
        public void setVillageId(Long villageId) { this.villageId = villageId; }

        public String getVillageName() { return villageName; }
        public void setVillageName(String villageName) { this.villageName = villageName; }

        public String getCreatedBy() { return createdBy; }
        public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

        public LocalDate getStartDate() { return startDate; }
        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

        public LocalDate getEndDate() { return endDate; }
        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }
}