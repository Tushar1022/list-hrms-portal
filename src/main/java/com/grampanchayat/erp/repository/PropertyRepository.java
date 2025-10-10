package com.grampanchayat.erp.repository;

import com.grampanchayat.erp.entity.Property;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PropertyRepository extends JpaRepository<Property, Long> {
    Optional<Property> findByPropertyNumber(String propertyNumber);
    List<Property> findByOwnerId(Long ownerId);
    List<Property> findByVillageId(Long villageId);

    @Query("SELECT p FROM Property p WHERE p.owner.aadhaarNumber = :aadhaarNumber")
    List<Property> findByOwnerAadhaarNumber(@Param("aadhaarNumber") String aadhaarNumber);

    Boolean existsByPropertyNumber(String propertyNumber);
}