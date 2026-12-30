package com.hrms.reward;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface RecognitionRepository extends BaseRepository<Recognition> {
    List<Recognition> findByNomineeEmployeeIdOrderByCreatedAtDesc(Long nomineeEmployeeId);
    List<Recognition> findByStatusOrderByCreatedAtDesc(String status);
}
