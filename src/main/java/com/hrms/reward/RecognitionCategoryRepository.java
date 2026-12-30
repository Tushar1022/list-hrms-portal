package com.hrms.reward;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface RecognitionCategoryRepository extends BaseRepository<RecognitionCategory> {
    Optional<RecognitionCategory> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
