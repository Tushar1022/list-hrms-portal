package com.hrms.reward;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface RewardRecordRepository extends BaseRepository<RewardRecord> {
    List<RewardRecord> findByEmployeeIdOrderByAwardedAtDesc(Long employeeId);
    List<RewardRecord> findByRecognitionId(Long recognitionId);
}
