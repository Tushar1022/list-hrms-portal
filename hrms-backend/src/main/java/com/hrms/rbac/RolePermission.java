package com.hrms.rbac;

import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "role_permissions", uniqueConstraints = @UniqueConstraint(name = "uk_role_permission", columnNames = {"role_id", "permission_id"}))
@Getter
@Setter
public class RolePermission extends BaseEntity {
    @Column(nullable = false)
    private Long roleId;

    @Column(nullable = false)
    private Long permissionId;
}
