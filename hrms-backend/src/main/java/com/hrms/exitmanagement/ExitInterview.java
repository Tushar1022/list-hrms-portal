package com.hrms.exitmanagement;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "exit_interviews", indexes = @Index(name = "idx_exit_interview_exit", columnList = "exit_request_id"))
@Getter
@Setter
public class ExitInterview extends BaseEntity {
    @Column(name = "exit_request_id", nullable = false)
    private Long exitRequestId;
    @Column(length = 120)
    private String interviewer;
    private LocalDate interviewDate;
    @Column(length = 4000)
    private String feedback;
    @Column(name = "reason_category", length = 80)
    private String reasonCategory;
    private boolean recommend;
    @Column(name = "confidential_notes", length = 4000)
    private String confidentialNotes;
}
