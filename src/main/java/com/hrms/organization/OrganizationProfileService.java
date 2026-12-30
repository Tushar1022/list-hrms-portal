package com.hrms.organization;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import com.hrms.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationProfileService extends CrudService<OrganizationProfile> {

    private final OrganizationProfileRepository profileRepository;

    public OrganizationProfileService(OrganizationProfileRepository repository,
                                      OrganizationProfileRepository profileRepository) {
        super(repository, OrganizationProfile.class, "OrganizationProfile");
        this.profileRepository = profileRepository;
    }

    @Transactional(readOnly = true)
    public OrganizationProfile getProfile() {
        return profileRepository.findFirstByActiveTrueOrderByIdAsc()
                .orElseThrow(() -> new ResourceNotFoundException("Organization profile not configured"));
    }

    @Transactional
    public OrganizationProfile saveProfile(OrganizationProfile patch, boolean allowCreate) {
        OrganizationProfile existing = profileRepository.findFirstByActiveTrueOrderByIdAsc().orElse(null);
        if (existing == null) {
            if (!allowCreate) {
                throw new ResourceNotFoundException("Organization profile not configured");
            }
            if (patch.getName() == null || patch.getName().isBlank() || patch.getCode() == null || patch.getCode().isBlank()) {
                throw new BusinessException("Organization name and code are required");
            }
            OrganizationProfile created = super.create(patch);
            auditService.logCurrent("PROFILE.UPDATE", entityType, created.getId(), "Created organization profile");
            return created;
        }
        copyNonNull(patch, existing);
        OrganizationProfile saved = repository.save(existing);
        auditService.logCurrent("PROFILE.UPDATE", entityType, saved.getId(), "Updated organization profile");
        return saved;
    }
}
