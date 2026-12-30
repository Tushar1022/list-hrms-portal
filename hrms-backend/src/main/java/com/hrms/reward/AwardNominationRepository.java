package com.hrms.reward;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface AwardNominationRepository extends BaseRepository<AwardNomination> {
    List<AwardNomination> findByNomineeEmployeeIdOrderByCreatedAtDesc(Long nomineeEmployeeId);
}
