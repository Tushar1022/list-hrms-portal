package com.hrms.rbac;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface RolePermissionRepository extends BaseRepository<RolePermission> {
    List<RolePermission> findByRoleId(Long roleId);
    Optional<RolePermission> findByRoleIdAndPermissionId(Long roleId, Long permissionId);
    void deleteByRoleId(Long roleId);
}
