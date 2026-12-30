package com.hrms.approval;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface ApprovalStepRepository extends BaseRepository<ApprovalStep> {
    List<ApprovalStep> findByDocumentTypeAndActiveTrueOrderByStepOrderAsc(String documentType);
    List<ApprovalStep> findAllByOrderByDocumentTypeAscStepOrderAsc();
}
