package com.hrms.settings;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrms.audit.AuditService;
import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class SystemSettingService implements CommandLineRunner {

    private static final Set<String> DATA_TYPES = Set.of("STRING", "INTEGER", "BOOLEAN", "DECIMAL", "JSON");

    private record DefaultDef(String key, String value, String category, String dataType,
                              String description, boolean editable, boolean sensitive) {
    }

    private static final List<DefaultDef> DEFAULTS = List.of(
            new DefaultDef("approval.sla.hours", "48", "APPROVAL", "INTEGER", "Default approval SLA in hours", true, false),
            new DefaultDef("approval.reminder.interval.hours", "24", "APPROVAL", "INTEGER", "Approval reminder interval in hours", true, false),
            new DefaultDef("leave.accrual.monthly.rate", "1.5", "LEAVE", "DECIMAL", "Default monthly leave accrual rate", true, false),
            new DefaultDef("leave.max.carry.forward.days", "30", "LEAVE", "INTEGER", "Maximum leave carry forward days", true, false),
            new DefaultDef("leave.allow.negative.balance", "false", "LEAVE", "BOOLEAN", "Allow negative leave balances", true, false),
            new DefaultDef("data.retention.days", "2555", "RETENTION", "INTEGER", "Employee data retention period in days", true, false),
            new DefaultDef("audit.retention.days", "365", "RETENTION", "INTEGER", "Audit log retention period in days", true, false),
            new DefaultDef("payroll.cutoff.day", "25", "PAYROLL", "INTEGER", "Monthly payroll input cutoff day", true, false),
            new DefaultDef("payroll.pay.day", "28", "PAYROLL", "INTEGER", "Monthly salary disbursement day", true, false),
            new DefaultDef("notification.email.enabled", "false", "NOTIFICATION", "BOOLEAN", "Enable outbound email notifications", true, false),
            new DefaultDef("notification.inapp.enabled", "true", "NOTIFICATION", "BOOLEAN", "Enable in-app notifications", true, false),
            new DefaultDef("document.max.upload.size.mb", "10", "DOCUMENT", "INTEGER", "Maximum document upload size in MB", true, false),
            new DefaultDef("document.allowed.extensions", "pdf,docx,xlsx,jpg,png", "DOCUMENT", "STRING", "Allowed document file extensions", true, false),
            new DefaultDef("company.name", "Acme Industries Pvt Ltd", "BRANDING", "STRING", "Display company name", true, false),
            new DefaultDef("company.brand.primary.color", "#1E40AF", "BRANDING", "STRING", "Primary brand color hex code", true, false),
            new DefaultDef("company.brand.logo.url", "", "BRANDING", "STRING", "Company logo URL", true, false),
            new DefaultDef("system.timezone", "Asia/Kolkata", "SYSTEM", "STRING", "Default system timezone", true, false),
            new DefaultDef("system.currency", "INR", "SYSTEM", "STRING", "Default currency code", true, false),
            new DefaultDef("organization.working.days", "MON,TUE,WED,THU,FRI", "SYSTEM", "STRING", "Standard weekly working days", true, false),
            new DefaultDef("scheduler.cron.document-expiry.override", "", "SCHEDULER", "STRING", "Optional cron override for document expiry job", true, false),
            new DefaultDef("scheduler.cron.overdue-training.override", "", "SCHEDULER", "STRING", "Optional cron override for overdue training job", true, false),
            new DefaultDef("integration.webhook.secret", "", "INTEGRATION", "STRING", "Outbound webhook signing secret", true, true),
            new DefaultDef("system.version", "1.0.0", "SYSTEM", "STRING", "Application version (read-only)", false, false)
    );

    private static final Map<String, DefaultDef> DEFAULT_BY_KEY = new HashMap<>();

    static {
        for (DefaultDef def : DEFAULTS) DEFAULT_BY_KEY.put(def.key(), def);
    }

    private final SystemSettingRepository repository;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public SystemSettingService(SystemSettingRepository repository, AuditService auditService, ObjectMapper objectMapper) {
        this.repository = repository;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedDefaults();
    }

    @Transactional
    public void seedDefaults() {
        for (DefaultDef def : DEFAULTS) {
            Optional<SystemSetting> existing = repository.findBySettingKey(def.key());
            if (existing.isPresent()) {
                SystemSetting s = existing.get();
                boolean changed = false;
                if (s.getDataType() == null) { s.setDataType(def.dataType()); changed = true; }
                if (s.getCategory() == null) { s.setCategory(def.category()); changed = true; }
                if (changed) repository.save(s);
                continue;
            }
            SystemSetting s = new SystemSetting();
            s.setSettingKey(def.key());
            s.setSettingValue(def.value());
            s.setCategory(def.category());
            s.setDataType(def.dataType());
            s.setDescription(def.description());
            s.setEditable(def.editable());
            s.setSensitive(def.sensitive());
            s.setActive(true);
            repository.save(s);
        }
    }

    public Optional<SystemSetting> findByKey(String key) {
        if (key == null || key.isBlank()) return Optional.empty();
        return repository.findBySettingKey(key.trim())
                .filter(SystemSetting::isActive);
    }

    public SystemSetting getByKey(String key) {
        return findByKey(key).orElseThrow(() -> new ResourceNotFoundException("Setting not found: " + key));
    }

    public String getString(String key, String defaultValue) {
        return getValue(key, String.class, defaultValue);
    }

    public int getInt(String key, int defaultValue) {
        return getValue(key, Integer.class, defaultValue);
    }

    public int getInteger(String key, int defaultValue) {
        return getInt(key, defaultValue);
    }

    public long getLong(String key, long defaultValue) {
        return getValue(key, Long.class, defaultValue);
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        return getValue(key, Boolean.class, defaultValue);
    }

    public BigDecimal getDecimal(String key, BigDecimal defaultValue) {
        return getValue(key, BigDecimal.class, defaultValue);
    }

    public <T> T getJson(String key, Class<T> type, T defaultValue) {
        Optional<SystemSetting> found = findByKey(key);
        if (found.isEmpty() || found.get().getSettingValue() == null || found.get().getSettingValue().isBlank()) {
            return defaultValue;
        }
        try {
            return objectMapper.readValue(found.get().getSettingValue(), type);
        } catch (Exception ex) {
            return defaultValue;
        }
    }

    public Object getTyped(String key, Object defaultValue) {
        Optional<SystemSetting> found = findByKey(key);
        if (found.isEmpty()) return defaultValue;
        SystemSetting s = found.get();
        String raw = s.getSettingValue();
        if (raw == null || raw.isBlank()) {
            return "STRING".equalsIgnoreCase(s.getDataType()) && raw != null ? raw : defaultValue;
        }
        try {
            return switch (normalizeDataType(s.getDataType())) {
                case "INTEGER" -> Long.parseLong(raw.trim());
                case "DECIMAL" -> new BigDecimal(raw.trim());
                case "BOOLEAN" -> parseBooleanStrict(raw.trim());
                case "JSON" -> objectMapper.readValue(raw, Object.class);
                default -> raw;
            };
        } catch (Exception ex) {
            return defaultValue;
        }
    }

    public <T> T getValue(String key, Class<T> type, T defaultValue) {
        if (type == null) return defaultValue;
        Optional<SystemSetting> found = findByKey(key);
        if (found.isEmpty()) return defaultValue;
        String raw = found.get().getSettingValue();
        if (raw == null) return defaultValue;
        if (raw.isBlank() && type != String.class) return defaultValue;
        try {
            Object converted = convert(raw, type);
            return type.cast(converted);
        } catch (Exception ex) {
            return defaultValue;
        }
    }

    private Object convert(String raw, Class<?> type) throws Exception {
        String trimmed = raw.trim();
        if (type == String.class) return raw;
        if (type == Integer.class || type == int.class) return Integer.parseInt(trimmed);
        if (type == Long.class || type == long.class) return Long.parseLong(trimmed);
        if (type == Short.class || type == short.class) return Short.parseShort(trimmed);
        if (type == Double.class || type == double.class) return Double.parseDouble(trimmed);
        if (type == Float.class || type == float.class) return Float.parseFloat(trimmed);
        if (type == BigDecimal.class) return new BigDecimal(trimmed);
        if (type == Boolean.class || type == boolean.class) return parseBooleanStrict(trimmed);
        if (type == Object.class) return objectMapper.readValue(raw, Object.class);
        return objectMapper.readValue(raw, type);
    }

    private Boolean parseBooleanStrict(String value) {
        if ("true".equalsIgnoreCase(value)) return Boolean.TRUE;
        if ("false".equalsIgnoreCase(value)) return Boolean.FALSE;
        throw new BusinessException("Invalid BOOLEAN value: " + value);
    }

    public List<SystemSetting> list(String category, String search) {
        String cat = category == null ? null : category.trim();
        String q = search == null ? null : search.trim().toLowerCase(Locale.ROOT);
        return repository.findAll().stream()
                .filter(SystemSetting::isActive)
                .filter(s -> cat == null || cat.isEmpty() || cat.equalsIgnoreCase(s.getCategory()))
                .filter(s -> q == null || q.isEmpty()
                        || contains(s.getSettingKey(), q)
                        || contains(s.getDescription(), q)
                        || (!s.isSensitive() && contains(s.getSettingValue(), q)))
                .sorted(Comparator.comparing((SystemSetting s) -> s.getCategory() == null ? "" : s.getCategory())
                        .thenComparing(SystemSetting::getSettingKey, Comparator.nullsLast(String::compareTo)))
                .toList();
    }

    public List<SystemSetting> listPublic() {
        return repository.findAll().stream()
                .filter(SystemSetting::isActive)
                .filter(s -> !s.isSensitive())
                .sorted(Comparator.comparing(SystemSetting::getSettingKey, Comparator.nullsLast(String::compareTo)))
                .toList();
    }

    private static boolean contains(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    @Transactional
    public SystemSetting upsert(String key, Map<String, Object> body) {
        if (key == null || key.isBlank()) throw new BusinessException("Setting key is required");
        String trimmedKey = key.trim();
        if (trimmedKey.length() > 120 || !trimmedKey.matches("[A-Za-z0-9._-]+")) {
            throw new BusinessException("Invalid setting key: " + key);
        }
        Map<String, Object> safeBody = body == null ? Map.of() : body;

        Optional<SystemSetting> existingOpt = repository.findBySettingKey(trimmedKey);
        SystemSetting existing = existingOpt.orElse(null);
        if (existing != null && !existing.isEditable()) {
            throw new BusinessException("Setting '" + trimmedKey + "' is not editable");
        }

        boolean hasValue = safeBody.containsKey("settingValue") || safeBody.containsKey("value");
        if (existing == null && !hasValue) {
            throw new BusinessException("settingValue is required for new setting '" + trimmedKey + "'");
        }

        DefaultDef def = DEFAULT_BY_KEY.get(trimmedKey);
        String dataType = firstNonBlank(
                asString(safeBody.get("dataType")),
                existing != null ? existing.getDataType() : null,
                def != null ? def.dataType() : null,
                "STRING");
        dataType = normalizeDataType(dataType);
        if (!DATA_TYPES.contains(dataType)) {
            throw new BusinessException("Unsupported dataType '" + dataType + "'. Allowed: " + DATA_TYPES);
        }

        String value = hasValue ? extractValue(safeBody) : existing.getSettingValue();
        String validatedValue = validateValue(dataType, value);

        SystemSetting target = existing != null ? existing : new SystemSetting();
        target.setSettingKey(trimmedKey);
        target.setSettingValue(validatedValue);
        target.setDataType(dataType);

        if (safeBody.get("category") != null && !String.valueOf(safeBody.get("category")).isBlank()) {
            target.setCategory(String.valueOf(safeBody.get("category")).trim().toUpperCase(Locale.ROOT));
        } else if (target.getCategory() == null || (existing == null && target.getCategory().equals("GENERAL"))) {
            int dot = trimmedKey.indexOf('.');
            target.setCategory((dot > 0 ? trimmedKey.substring(0, dot) : def != null ? def.category() : "GENERAL").toUpperCase(Locale.ROOT));
        }

        if (safeBody.get("description") != null) {
            String desc = String.valueOf(safeBody.get("description"));
            target.setDescription(desc.length() > 500 ? desc.substring(0, 500) : desc);
        } else if (existing == null && def != null) {
            target.setDescription(def.description());
        }

        if (existing == null) {
            target.setEditable(safeBody.get("editable") instanceof Boolean b ? b : def == null || def.editable());
            target.setSensitive(safeBody.get("sensitive") instanceof Boolean b ? b : def != null && def.sensitive());
            target.setActive(true);
        } else {
            if (safeBody.get("editable") instanceof Boolean b) target.setEditable(b);
            if (safeBody.get("sensitive") instanceof Boolean b) target.setSensitive(b);
        }

        String oldValue = existing != null ? existing.getSettingValue() : null;
        boolean sensitiveNow = target.isSensitive();
        SystemSetting saved = repository.save(target);
        String oldDisplay = sensitiveNow ? "***" : oldValue;
        String newDisplay = sensitiveNow ? "***" : saved.getSettingValue();
        auditService.logCurrent(existing == null ? "SYSTEM.SETTINGS.CREATE" : "SYSTEM.SETTINGS.UPDATE",
                "SYSTEM_SETTING", saved.getId(),
                "Setting " + trimmedKey + " value: " + oldDisplay + " -> " + newDisplay);
        return saved;
    }

    @Transactional
    public List<SystemSetting> bulkUpsert(List<Map<String, Object>> items) {
        if (items == null || items.isEmpty()) return List.of();
        List<SystemSetting> saved = new ArrayList<>();
        for (Map<String, Object> item : items) {
            Object rawKey = item.get("settingKey") != null ? item.get("settingKey") : item.get("key");
            if (rawKey == null) throw new BusinessException("Each bulk item must include settingKey");
            Map<String, Object> body = new LinkedHashMap<>(item);
            if (!body.containsKey("settingValue") && !body.containsKey("value")) {
                throw new BusinessException("Each bulk item must include settingValue for " + rawKey);
            }
            saved.add(upsert(String.valueOf(rawKey), body));
        }
        auditService.logCurrent("SYSTEM.SETTINGS.BULK_UPDATE", "SYSTEM_SETTING", null,
                "Bulk upserted " + saved.size() + " settings");
        return saved;
    }

    private String extractValue(Map<String, Object> body) {
        Object raw = body.containsKey("settingValue") ? body.get("settingValue") : body.get("value");
        if (raw == null) return "";
        if (raw instanceof String s) return s;
        if (raw instanceof Boolean || raw instanceof Number) return raw.toString();
        try {
            return objectMapper.writeValueAsString(raw);
        } catch (Exception ex) {
            return String.valueOf(raw);
        }
    }

    private String validateValue(String dataType, String value) {
        String v = value == null ? "" : value;
        try {
            switch (dataType) {
                case "INTEGER" -> {
                    if (v.isBlank()) throw new BusinessException("INTEGER setting value cannot be blank");
                    Long.parseLong(v.trim());
                }
                case "DECIMAL" -> {
                    if (v.isBlank()) throw new BusinessException("DECIMAL setting value cannot be blank");
                    new BigDecimal(v.trim());
                }
                case "BOOLEAN" -> parseBooleanStrict(v.trim());
                case "JSON" -> {
                    if (v.isBlank()) throw new BusinessException("JSON setting value cannot be blank");
                    objectMapper.readTree(v);
                }
                default -> { }
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException("Invalid " + dataType + " value for setting");
        }
        return v;
    }

    private static String normalizeDataType(String dataType) {
        return dataType == null ? "STRING" : dataType.trim().toUpperCase(Locale.ROOT);
    }

    private static String asString(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) if (v != null && !v.isBlank()) return v;
        return null;
    }
}
