package com.hrms.schedule;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ScheduleViews {

    private ScheduleViews() {
    }

    public static Map<String, Object> toView(Object entity) {
        Map<String, Object> view = new LinkedHashMap<>();
        Class<?> current = entity.getClass();
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    view.put(field.getName(), field.get(entity));
                } catch (IllegalAccessException ignored) {
                }
            }
            current = current.getSuperclass();
        }
        return view;
    }
}
