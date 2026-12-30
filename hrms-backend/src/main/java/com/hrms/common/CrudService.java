package com.hrms.common;

import com.hrms.audit.AuditService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.Map;

public abstract class CrudService<E extends BaseEntity> {

    @Autowired
    protected AuditService auditService;

    protected final BaseRepository<E> repository;
    protected final Class<E> entityClass;
    protected final String entityType;

    protected CrudService(BaseRepository<E> repository, Class<E> entityClass, String entityType) {
        this.repository = repository;
        this.entityClass = entityClass;
        this.entityType = entityType;
    }

    @Transactional(readOnly = true)
    public PageResponse<E> list(String search, Map<String, String> filters, Boolean activeOnly,
                                String dateField, LocalDate fromDate, LocalDate toDate,
                                int page, int size, String sortBy, String sortDir) {
        Specification<E> spec = SpecificationBuilder.build(entityClass, search, filters, activeOnly,
                dateField, fromDate, toDate);
        String safeSort = sortBy != null && !sortBy.isBlank() ? sortBy : "id";
        Sort.Direction direction = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)),
                Sort.by(direction, safeSort));
        Page<E> result = repository.findAll(spec, pageable);
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }

    @Transactional(readOnly = true)
    public E get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(entityType, id));
    }

    @Transactional
    public E create(E entity) {
        entity.setId(null);
        E saved = repository.save(entity);
        auditService.logCreate(saved, entityType);
        return saved;
    }

    @Transactional
    public E update(Long id, E patch) {
        E existing = get(id);
        copyNonNull(patch, existing);
        E saved = repository.save(existing);
        auditService.logUpdate(saved, entityType);
        return saved;
    }

    @Transactional
    public E deactivate(Long id) {
        E existing = get(id);
        existing.setActive(false);
        E saved = repository.save(existing);
        auditService.logStatus("DEACTIVATE", entityType, id, "Deactivated " + entityType + " #" + id);
        return saved;
    }

    public static void copyNonNull(Object source, Object target) {
        Class<?> type = target.getClass();
        while (type != null && type != Object.class) {
            for (Field field : type.getDeclaredFields()) {
                if (field.isSynthetic() || java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                String name = field.getName();
                if (name.equals("id") || name.equals("createdAt") || name.equals("updatedAt")
                        || name.equals("createdBy") || name.equals("updatedBy")) continue;
                try {
                    Field src = findField(source.getClass(), name);
                    if (src == null) continue;
                    src.setAccessible(true);
                    Object value = src.get(source);
                    if (value != null) {
                        field.setAccessible(true);
                        field.set(target, value);
                    }
                } catch (IllegalAccessException ignored) {
                }
            }
            type = type.getSuperclass();
        }
    }

    private static Field findField(Class<?> type, String name) {
        while (type != null && type != Object.class) {
            try {
                return type.getDeclaredField(name);
            } catch (NoSuchFieldException ex) {
                type = type.getSuperclass();
            }
        }
        return null;
    }
}
