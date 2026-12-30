package com.hrms.document;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface LetterTemplateRepository extends BaseRepository<LetterTemplate> {
    Optional<LetterTemplate> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
