package com.hrms.rbac;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface UserRoleRepository extends BaseRepository<UserRole> {
    List<UserRole> findByUserId(Long userId);
    List<UserRole> findByRoleId(Long roleId);
    Optional<UserRole> findByUserIdAndRoleId(Long userId, Long roleId);
    void deleteByUserId(Long userId);
}
