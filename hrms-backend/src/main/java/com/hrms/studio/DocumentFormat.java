package com.hrms.studio;

import com.hrms.common.BusinessException;

import java.util.Arrays;
import java.util.Locale;

public enum DocumentFormat {
    PDF("application/pdf", "pdf"),
    HTML("text/html; charset=UTF-8", "html"),
    CSV("text/csv; charset=UTF-8", "csv"),
    XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx"),
    ZIP("application/zip", "zip");

    private final String contentType;
    private final String extension;

    DocumentFormat(String contentType, String extension) {
        this.contentType = contentType;
        this.extension = extension;
    }

    public String contentType() {
        return contentType;
    }

    public String extension() {
        return extension;
    }

    public static DocumentFormat from(String value) {
        if (value == null || value.isBlank()) return PDF;
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(f -> f.name().equals(normalized) || f.extension.equalsIgnoreCase(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Unsupported document format: " + value));
    }
}
