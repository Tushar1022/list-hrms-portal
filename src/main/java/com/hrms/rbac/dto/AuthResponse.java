package com.hrms.rbac.dto;

import java.util.List;
import java.util.Set;

public record AuthResponse(
        String token,
        Long userId,
        Long employeeId,
        String username,
        String email,
        String fullName,
        Set<String> roles,
        Set<String> permissions,
        boolean mfaRequired,
        String mfaChallengeToken
) {
}
