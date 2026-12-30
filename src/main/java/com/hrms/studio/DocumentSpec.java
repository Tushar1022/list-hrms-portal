package com.hrms.studio;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record DocumentSpec(
        DocumentType documentType,
        String title,
        String subtitle,
        DocumentCategory category,
        String referenceNo,
        LocalDate issueDate,
        String organizationName,
        String organizationTagline,
        String organizationAddress,
        String recipientName,
        String recipientLines,
        Map<String, String> keyValues,
        List<String> paragraphs,
        List<DocumentSection> sections,
        DocumentTable table,
        String callout,
        boolean showLetterhead,
        boolean showQrVerification,
        boolean showSignature,
        String signatureLeftLabel,
        String signatureRightLabel,
        String watermark,
        String accentColor,
        String verificationToken,
        String checksumSnippet,
        boolean landscape,
        Map<String, String> metadata
) {

    public static Builder builder(DocumentType type) {
        return new Builder(type);
    }

    public boolean hasTable() {
        return table != null && !table.isEmpty();
    }

    public boolean hasSignature() {
        return showSignature;
    }

    public static final class Builder {
        private final DocumentType documentType;
        private String title;
        private String subtitle;
        private DocumentCategory category;
        private String referenceNo;
        private LocalDate issueDate = LocalDate.now();
        private String organizationName = "Organization HRMS Portal";
        private String organizationTagline = "Human Resources & Administration";
        private String organizationAddress;
        private String recipientName;
        private String recipientLines;
        private final Map<String, String> keyValues = new LinkedHashMap<>();
        private final List<String> paragraphs = new ArrayList<>();
        private final List<DocumentSection> sections = new ArrayList<>();
        private DocumentTable table;
        private String callout;
        private boolean showLetterhead = true;
        private boolean showQrVerification = true;
        private boolean showSignature = true;
        private String signatureLeftLabel = "Authorized Signatory\nHuman Resources Department";
        private String signatureRightLabel = "Employee Acknowledgement\nSignature & Date";
        private String watermark = "List Software";
        private String accentColor = "#D97706";
        private String verificationToken;
        private String checksumSnippet;
        private boolean landscape;
        private final Map<String, String> metadata = new LinkedHashMap<>();

        private Builder(DocumentType documentType) {
            this.documentType = documentType;
            this.title = documentType.label();
            this.category = documentType.category();
        }

        public Builder title(String title) {
            this.title = title;
            return this;
        }

        public Builder subtitle(String subtitle) {
            this.subtitle = subtitle;
            return this;
        }

        public Builder category(DocumentCategory category) {
            this.category = category;
            return this;
        }

        public Builder referenceNo(String referenceNo) {
            this.referenceNo = referenceNo;
            return this;
        }

        public Builder issueDate(LocalDate issueDate) {
            if (issueDate != null) this.issueDate = issueDate;
            return this;
        }

        public Builder organizationName(String organizationName) {
            if (organizationName != null && !organizationName.isBlank()) this.organizationName = organizationName;
            return this;
        }

        public Builder organizationTagline(String tagline) {
            if (tagline != null && !tagline.isBlank()) this.organizationTagline = tagline;
            return this;
        }

        public Builder organizationAddress(String address) {
            this.organizationAddress = address;
            return this;
        }

        public Builder recipientName(String name) {
            this.recipientName = name;
            return this;
        }

        public Builder recipientLines(String lines) {
            this.recipientLines = lines;
            return this;
        }

        public Builder kv(String key, String value) {
            if (key != null) this.keyValues.put(key, value == null ? "—" : value);
            return this;
        }

        public Builder keyValues(Map<String, String> values) {
            if (values != null) values.forEach(this::kv);
            return this;
        }

        public Builder paragraph(String paragraph) {
            if (paragraph != null && !paragraph.isBlank()) this.paragraphs.add(paragraph.trim());
            return this;
        }

        public Builder paragraphs(List<String> items) {
            if (items != null) items.forEach(this::paragraph);
            return this;
        }

        public Builder section(DocumentSection section) {
            if (section != null) this.sections.add(section);
            return this;
        }

        public Builder sections(List<DocumentSection> items) {
            if (items != null) items.forEach(this::section);
            return this;
        }

        public Builder table(DocumentTable table) {
            this.table = table;
            return this;
        }

        public Builder callout(String callout) {
            this.callout = callout;
            return this;
        }

        public Builder showLetterhead(boolean show) {
            this.showLetterhead = show;
            return this;
        }

        public Builder showQrVerification(boolean show) {
            this.showQrVerification = show;
            return this;
        }

        public Builder showSignature(boolean show) {
            this.showSignature = show;
            return this;
        }

        public Builder signatureLabels(String left, String right) {
            if (left != null && !left.isBlank()) this.signatureLeftLabel = left;
            if (right != null && !right.isBlank()) this.signatureRightLabel = right;
            return this;
        }

        public Builder watermark(String watermark) {
            this.watermark = watermark;
            return this;
        }

        public Builder accentColor(String accentColor) {
            if (accentColor != null && !accentColor.isBlank()) this.accentColor = accentColor;
            return this;
        }

        public Builder verificationToken(String verificationToken) {
            this.verificationToken = verificationToken;
            return this;
        }

        public Builder checksumSnippet(String checksumSnippet) {
            this.checksumSnippet = checksumSnippet;
            return this;
        }

        public Builder landscape(boolean landscape) {
            this.landscape = landscape;
            return this;
        }

        public Builder metadata(String key, String value) {
            if (key != null) this.metadata.put(key, value == null ? "" : value);
            return this;
        }

        public Builder metadata(Map<String, String> values) {
            if (values != null) this.metadata.putAll(values);
            return this;
        }

        public DocumentSpec build() {
            return new DocumentSpec(
                    documentType, title, subtitle, category, referenceNo, issueDate,
                    organizationName, organizationTagline, organizationAddress,
                    recipientName, recipientLines, Map.copyOf(keyValues), List.copyOf(paragraphs),
                    List.copyOf(sections), table, callout, showLetterhead, showQrVerification,
                    showSignature, signatureLeftLabel, signatureRightLabel, watermark,
                    accentColor, verificationToken, checksumSnippet, landscape, Map.copyOf(metadata));
        }
    }
}
