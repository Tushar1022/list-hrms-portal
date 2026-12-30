package com.hrms.request;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface RequestTypeRepository extends BaseRepository<RequestType> {
    Optional<RequestType> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
