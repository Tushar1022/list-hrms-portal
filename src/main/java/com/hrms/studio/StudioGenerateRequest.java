package com.hrms.studio;

import java.util.Map;

public record StudioGenerateRequest(
        String documentType,
        Long employeeId,
        String format,
        Map<String, String> overrides,
        String filename
) {
}
