package com.hrms.rbac;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface UserAccountRepository extends BaseRepository<UserAccount> {
    Optional<UserAccount> findByUsername(String username);
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    Optional<UserAccount> findByEmployeeId(Long employeeId);
    boolean existsByUsername(String username);
    boolean existsByEmailIgnoreCase(String email);
}
