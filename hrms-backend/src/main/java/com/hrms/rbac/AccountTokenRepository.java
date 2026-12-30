package com.hrms.rbac;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface AccountTokenRepository extends BaseRepository<AccountToken> {
    Optional<AccountToken> findByTokenAndType(String token, String type);
}
