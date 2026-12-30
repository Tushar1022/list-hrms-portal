package com.hrms.organization;

import com.hrms.common.BaseRepository;
import java.util.Optional;

public interface OrganizationProfileRepository extends BaseRepository<OrganizationProfile> {
    Optional<OrganizationProfile> findFirstByActiveTrueOrderByIdAsc();
}
