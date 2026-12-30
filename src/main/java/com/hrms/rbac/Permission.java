package com.hrms.rbac;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "permissions", uniqueConstraints = @UniqueConstraint(name = "uk_permission_code", columnNames = "code"),
        indexes = @Index(name = "idx_permission_module", columnList = "module"))
@Getter
@Setter
public class Permission extends BaseEntity {
    @Column(nullable = false, length = 120)
    private String code;

    @Column(nullable = false, length = 60)
    private String module;

    @Column(nullable = false, length = 60)
    private String action;

    @Column(length = 30)
    private String dataScope;

    @Column(name = "is_sensitive", nullable = false)
    private boolean sensitive;

    @Column(length = 255)
    private String description;
}
