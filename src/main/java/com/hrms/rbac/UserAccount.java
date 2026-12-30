package com.hrms.rbac;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_accounts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_account_username", columnNames = "username"),
        @UniqueConstraint(name = "uk_account_email", columnNames = "email")
}, indexes = @Index(name = "idx_account_employee", columnList = "employee_id"))
@Getter
@Setter
public class UserAccount extends BaseEntity {
    @Column(nullable = false, length = 120)
    private String username;

    @Column(nullable = false, length = 160)
    private String email;

    @JsonIgnore
    @Column(nullable = false)
    private String passwordHash;

    @Column(length = 120)
    private String fullName;

    @Column(length = 30)
    private String mobile;

    @Column(name = "employee_id")
    private Long employeeId;

    private boolean mfaEnabled;
    @JsonIgnore
    @Column(length = 64)
    private String mfaSecret;

    private boolean passwordChangeRequired;

    private int failedLoginAttempts;

    private LocalDateTime lockedUntil;

    private LocalDateTime lastLoginAt;
}
