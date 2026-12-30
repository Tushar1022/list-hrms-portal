package com.hrms.schedule;

import com.hrms.common.BaseRepository;

import java.util.Optional;

public interface ShiftRepository extends BaseRepository<Shift> {

    Optional<Shift> findByCode(String code);

    Optional<Shift> findByCodeIgnoreCase(String code);
}
