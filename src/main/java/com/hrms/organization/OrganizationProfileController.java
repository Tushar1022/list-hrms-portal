package com.hrms.organization;

import com.hrms.common.ApiResponse;
import com.hrms.security.RequirePermission;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/organization/profile")
public class OrganizationProfileController {

    private final OrganizationProfileService profileService;

    public OrganizationProfileController(OrganizationProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    @RequirePermission({"ORG.PROFILE.VIEW"})
    public ApiResponse<OrganizationProfile> get() {
        return ApiResponse.ok(profileService.getProfile());
    }

    @PutMapping
    @RequirePermission({"ORG.PROFILE.MANAGE"})
    public ApiResponse<OrganizationProfile> update(@RequestBody OrganizationProfile patch) {
        return ApiResponse.ok("Updated successfully", profileService.saveProfile(patch, true));
    }

    @PostMapping
    @RequirePermission({"ORG.PROFILE.MANAGE"})
    public ApiResponse<OrganizationProfile> create(@RequestBody OrganizationProfile profile) {
        return ApiResponse.ok("Created successfully", profileService.saveProfile(profile, true));
    }
}
