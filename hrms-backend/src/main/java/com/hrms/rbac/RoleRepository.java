package com.hrms.rbac;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface RoleRepository extends BaseRepository<Role> {
    Optional<Role> findByCode(String code);
    List<Role> findByActiveTrueOrderByNameAsc();
    List<Role> findAllByOrderByNameAsc();
}
