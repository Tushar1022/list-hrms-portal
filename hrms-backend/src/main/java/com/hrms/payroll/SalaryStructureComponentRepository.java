package com.hrms.payroll;

import com.hrms.common.BaseRepository;

import java.util.List;
import java.util.Optional;

public interface SalaryStructureComponentRepository extends BaseRepository<SalaryStructureComponent> {
    List<SalaryStructureComponent> findByStructureIdOrderBySortOrderAscIdAsc(Long structureId);
    Optional<SalaryStructureComponent> findByStructureIdAndComponentId(Long structureId, Long componentId);
    void deleteByStructureId(Long structureId);
}
