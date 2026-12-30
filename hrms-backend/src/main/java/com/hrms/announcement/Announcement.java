package com.hrms.announcement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "announcements", indexes = {
        @Index(name = "idx_announcement_publish", columnList = "publish_at"),
        @Index(name = "idx_announcement_category", columnList = "category")
})
@Getter
@Setter
public class Announcement extends BaseEntity {
    @Column(nullable = false, length = 250)
    private String title;
    @Lob
    @Column(nullable = false)
    private String content;
    @Column(length = 40)
    private String category = "GENERAL";
    @Column(name = "target_audience", length = 40)
    private String targetAudience = "ALL";
    @Column(name = "target_value", length = 120)
    private String targetValue;
    private LocalDateTime publishAt;
    private LocalDateTime expiresAt;
    private boolean pinned;
    private boolean published;
}
