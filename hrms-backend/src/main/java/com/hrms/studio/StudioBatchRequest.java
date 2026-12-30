package com.hrms.studio;

import java.util.List;
import java.util.Map;

public record StudioBatchRequest(
        List<Long> employeeIds,
        List<String> documentTypes,
        String format,
        Map<String, String> overrides,
        String filename
) {
}
