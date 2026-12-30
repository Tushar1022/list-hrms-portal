package com.hrms.exitmanagement;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface ExitInterviewRepository extends BaseRepository<ExitInterview> {
    List<ExitInterview> findByExitRequestId(Long exitRequestId);
}
