package com.hrms.common;

import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class SpecificationBuilder {

    private static final Map<Class<?>, List<Field>> FIELD_CACHE = new ConcurrentHashMap<>();
    private static final Set<String> EXCLUDED = Set.of("password", "passwordHash", "createdBy", "updatedBy");

    private SpecificationBuilder() {
    }

    public static <E extends BaseEntity> Specification<E> build(Class<E> entityClass,
                                                                String search,
                                                                Map<String, String> filters,
                                                                Boolean activeOnly,
                                                                String dateField,
                                                                LocalDate fromDate,
                                                                LocalDate toDate) {
        List<Field> fields = fieldsOf(entityClass);
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (activeOnly != null) {
                predicates.add(cb.equal(root.get("active"), activeOnly));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                List<Predicate> searchPredicates = new ArrayList<>();
                for (Field field : fields) {
                    if (field.getType() == String.class && !EXCLUDED.contains(field.getName())) {
                        searchPredicates.add(cb.like(cb.lower(root.get(field.getName())), pattern));
                    }
                }
                if (!searchPredicates.isEmpty()) {
                    predicates.add(cb.or(searchPredicates.toArray(new Predicate[0])));
                }
            }
            if (filters != null) {
                for (Map.Entry<String, String> entry : filters.entrySet()) {
                    if (entry.getValue() == null || entry.getValue().isBlank()) continue;
                    String key = entry.getKey();
                    String value = entry.getValue();
                    boolean like = key.endsWith("~");
                    String fieldName = like ? key.substring(0, key.length() - 1) : key;
                    Field field = fields.stream().filter(f -> f.getName().equals(fieldName)).findFirst().orElse(null);
                    if (field == null || EXCLUDED.contains(fieldName)) continue;
                    Path<?> path = root.get(fieldName);
                    if (like && field.getType() == String.class) {
                        predicates.add(cb.like(cb.lower(path.as(String.class)), "%" + value.toLowerCase() + "%"));
                    } else if (field.getType() == String.class) {
                        predicates.add(cb.equal(cb.lower(path.as(String.class)), value.toLowerCase()));
                    } else if (field.getType().isEnum()) {
                        try {
                            @SuppressWarnings({"unchecked", "rawtypes"})
                            Object enumVal = Enum.valueOf((Class<? extends Enum>) field.getType(), value.toUpperCase());
                            predicates.add(cb.equal(path, enumVal));
                        } catch (IllegalArgumentException ignored) {
                            predicates.add(cb.disjunction());
                        }
                    } else if (field.getType() == boolean.class || field.getType() == Boolean.class) {
                        predicates.add(cb.equal(path.as(Boolean.class), Boolean.valueOf(value)));
                    } else if (Number.class.isAssignableFrom(field.getType()) || field.getType().isPrimitive()) {
                        try {
                            predicates.add(cb.equal(path, Long.valueOf(value)));
                        } catch (NumberFormatException ignored) {
                            predicates.add(cb.disjunction());
                        }
                    } else if (field.getType() == LocalDateTime.class || field.getType() == LocalDate.class) {
                        try {
                            predicates.add(cb.equal(path, LocalDate.parse(value)));
                        } catch (Exception ignored) {
                            predicates.add(cb.disjunction());
                        }
                    } else {
                        predicates.add(cb.equal(path, value));
                    }
                }
            }
            if (dateField != null && (fromDate != null || toDate != null)) {
                Field field = fields.stream().filter(f -> f.getName().equals(dateField)).findFirst().orElse(null);
                if (field != null && field.getType() == LocalDate.class) {
                    Path<LocalDate> path = root.get(dateField);
                    if (fromDate != null) predicates.add(cb.greaterThanOrEqualTo(path, fromDate));
                    if (toDate != null) predicates.add(cb.lessThanOrEqualTo(path, toDate));
                } else if (field != null && field.getType() == LocalDateTime.class) {
                    Path<LocalDateTime> path = root.get(dateField);
                    if (fromDate != null) predicates.add(cb.greaterThanOrEqualTo(path, fromDate.atStartOfDay()));
                    if (toDate != null) predicates.add(cb.lessThanOrEqualTo(path, toDate.atTime(LocalTime.MAX)));
                }
            }
            if (query != null) {
                query.distinct(true);
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static List<Field> fieldsOf(Class<?> type) {
        return FIELD_CACHE.computeIfAbsent(type, clazz -> {
            List<Field> result = new ArrayList<>();
            Class<?> current = clazz;
            while (current != null && current != Object.class) {
                for (Field field : current.getDeclaredFields()) {
                    if (!field.isSynthetic() && !java.lang.reflect.Modifier.isStatic(field.getModifiers())
                            && !field.getType().isInterface() && !Collection.class.isAssignableFrom(field.getType())
                            && !field.getName().equals("password")) {
                        result.add(field);
                    }
                }
                current = current.getSuperclass();
            }
            return result;
        });
    }
}
