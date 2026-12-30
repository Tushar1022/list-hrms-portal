package com.hrms.approval;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface ApprovalActionRepository extends BaseRepository<ApprovalAction> {
    List<ApprovalAction> findByDocumentTypeAndDocumentIdOrderByStepOrderAscIdAsc(String documentType, Long documentId);
    Optional<ApprovalAction> findFirstByDocumentTypeAndDocumentIdAndDecisionOrderByStepOrderDescIdDesc(String documentType, Long documentId, String decision);
    List<ApprovalAction> findByDecisionOrderByIdDesc(String decision);
    long countByApproverIdAndDecision(Long approverId, String decision);
}
