package com.hrms.reward;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "reward_records", indexes = {
        @Index(name = "idx_reward_employee", columnList = "employee_id"),
        @Index(name = "idx_reward_recognition", columnList = "recognition_id")
})
@Getter
@Setter
public class RewardRecord extends BaseEntity {
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;
    private Long recognitionId;
    @Column(length = 100)
    private String awardType;
    private int points;
    private LocalDateTime awardedAt;
    @Column(length = 1000)
    private String remarks;
}
