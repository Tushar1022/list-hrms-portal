package com.hrms.rbac;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "account_tokens", indexes = @Index(name = "idx_account_token", columnList = "token"))
@Getter
@Setter
public class AccountToken extends BaseEntity {
    @Column(nullable = false, length = 128)
    private String token;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 40)
    private String type;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    private boolean used;
}
