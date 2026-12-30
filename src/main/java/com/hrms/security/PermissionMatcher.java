package com.hrms.security;

import java.util.Set;

public final class PermissionMatcher {
    private PermissionMatcher() {
    }

    public record Parsed(String module, String action, DataScope scope) {
    }

    public static Parsed parse(String code) {
        String[] parts = code.split("\\.");
        String module = parts.length > 0 ? parts[0] : "";
        String action = parts.length > 1 ? parts[1] : "";
        DataScope scope = null;
        if (parts.length > 2) {
            try {
                scope = DataScope.valueOf(parts[2]);
            } catch (IllegalArgumentException ignored) {
                action = String.join(".", java.util.Arrays.copyOfRange(parts, 1, parts.length));
            }
        }
        return new Parsed(module, action, scope);
    }

    public static boolean hasPermission(Set<String> granted, String required) {
        if (granted == null || required == null) return false;
        if (granted.contains("*") || granted.contains(required)) return true;
        Parsed req = parse(required);
        if (req.scope() == null) return false;
        DataScope best = bestScope(granted, required);
        return best != null && best.covers(req.scope());
    }

    public static DataScope bestScope(Set<String> granted, String required) {
        if (granted == null) return null;
        Parsed req = parse(required);
        DataScope best = null;
        for (String code : granted) {
            if ("*".equals(code)) return DataScope.ALL;
            Parsed g = parse(code);
            if (g.module().equals(req.module()) && g.action().equals(req.action()) && g.scope() != null) {
                if (best == null || g.scope().ordinal() > best.ordinal()) best = g.scope();
            }
        }
        return best;
    }
}
