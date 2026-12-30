package com.hrms.attendance;

import com.hrms.common.BaseRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface PunchEventRepository extends BaseRepository<PunchEvent> {

    List<PunchEvent> findByEmployeeIdAndPunchTimeBetweenOrderByPunchTimeAsc(Long employeeId,
                                                                            LocalDateTime from,
                                                                            LocalDateTime to);
}
