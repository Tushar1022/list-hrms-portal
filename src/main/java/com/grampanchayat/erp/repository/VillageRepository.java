package com.grampanchayat.erp.repository;

import com.grampanchayat.erp.entity.Village;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VillageRepository extends JpaRepository<Village, Long> {
    Optional<Village> findByCode(String code);
    Boolean existsByCode(String code);
}