package com.hrms.studio;

import com.hrms.common.BusinessException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class DocumentBuilderRegistry {

    private final Map<DocumentType, DocumentBuilder> builders = new EnumMap<>(DocumentType.class);

    public DocumentBuilderRegistry(List<DocumentBuilder> candidates) {
        for (DocumentType type : DocumentType.values()) {
            candidates.stream()
                    .filter(c -> c.supports(type))
                    .findFirst()
                    .ifPresent(c -> builders.put(type, c));
        }
    }

    public DocumentSpec build(DocumentType type, Long employeeId, Map<String, String> overrides,
                              String referenceNo, String verificationToken, StudioDataResolver data) {
        DocumentBuilder builder = builders.get(type);
        if (builder == null) {
            throw new BusinessException("No document builder registered for " + type.name());
        }
        DocumentSpec spec = builder.build(type, employeeId, overrides, referenceNo, verificationToken);
        if (spec == null) {
            throw new BusinessException("Failed to build document specification for " + type.name());
        }
        return spec;
    }

    public int supportedCount() {
        return builders.size();
    }
}
