package com.hrms.leave;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface LeavePolicyRepository extends BaseRepository<LeavePolicy> {

    List<LeavePolicy> findByLeaveTypeId(Long leaveTypeId);

    List<LeavePolicy> findByLeaveTypeIdAndEmploymentType(Long leaveTypeId, String employmentType);
}
