package com.hrms.organization;

import com.hrms.common.BusinessException;
import com.hrms.common.CrudService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class HolidayService extends CrudService<Holiday> {

    public HolidayService(HolidayRepository repository) {
        super(repository, Holiday.class, "Holiday");
    }

    @Override
    public Holiday create(Holiday entity) {
        validate(entity.getName(), entity.getHolidayDate());
        checkDuplicate(null, entity.getName(), entity.getHolidayDate());
        return super.create(entity);
    }

    @Override
    public Holiday update(Long id, Holiday patch) {
        Holiday existing = get(id);
        String name = patch.getName() != null ? patch.getName() : existing.getName();
        LocalDate date = patch.getHolidayDate() != null ? patch.getHolidayDate() : existing.getHolidayDate();
        validate(name, date);
        checkDuplicate(id, name, date);
        return super.update(id, patch);
    }

    private void validate(String name, LocalDate date) {
        if (name == null || name.isBlank()) {
            throw new BusinessException("Holiday name is required");
        }
        if (date == null) {
            throw new BusinessException("Holiday date is required");
        }
    }

    private void checkDuplicate(Long id, String name, LocalDate date) {
        boolean duplicate = repository.findAll().stream()
                .anyMatch(existing -> name.equalsIgnoreCase(existing.getName())
                        && date.equals(existing.getHolidayDate())
                        && (id == null || !id.equals(existing.getId())));
        if (duplicate) {
            throw new BusinessException("Holiday already exists for " + name + " on " + date);
        }
    }
}
