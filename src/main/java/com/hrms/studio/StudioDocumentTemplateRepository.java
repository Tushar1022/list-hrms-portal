package com.hrms.studio;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface StudioDocumentTemplateRepository extends BaseRepository<StudioDocumentTemplate> {
    Optional<StudioDocumentTemplate> findByCode(String code);

    List<StudioDocumentTemplate> findByDocumentTypeAndActiveTrue(DocumentType documentType);

    List<StudioDocumentTemplate> findByActiveTrueOrderByIdAsc();
}
