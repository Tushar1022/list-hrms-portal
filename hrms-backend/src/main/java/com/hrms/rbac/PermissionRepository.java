package com.hrms.rbac;

import com.hrms.common.BaseRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PermissionRepository extends BaseRepository<Permission> {
    Optional<Permission> findByCode(String code);
    List<Permission> findByModuleOrderByCode(String module);
    List<Permission> findAllByOrderByModuleAscCodeAsc();
}
