package com.grampanchayat.erp.repository;

import com.grampanchayat.erp.entity.TaxType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaxTypeRepository extends JpaRepository<TaxType, Long> {
    List<TaxType> findByIsActiveTrue();
}