package com.hrms.exitmanagement;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface FinalSettlementRepository extends BaseRepository<FinalSettlementInput> {
    List<FinalSettlementInput> findByExitRequestId(Long exitRequestId);
}
