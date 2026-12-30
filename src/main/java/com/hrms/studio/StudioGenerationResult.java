package com.hrms.studio;

import java.time.LocalDateTime;

public record StudioGenerationResult(
        byte[] bytes,
        String filename,
        String contentType,
        DocumentFormat format,
        String referenceNo,
        String verificationToken,
        String checksum,
        Long documentId,
        String title,
        LocalDateTime generatedAt
) {
}
