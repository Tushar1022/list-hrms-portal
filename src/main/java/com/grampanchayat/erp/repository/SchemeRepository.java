package com.grampanchayat.erp.repository;

import com.grampanchayat.erp.entity.Scheme;
import com.grampanchayat.erp.entity.SchemeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SchemeRepository extends JpaRepository<Scheme, Long> {
    List<Scheme> findByStatus(SchemeStatus status);

    @Query("SELECT s FROM Scheme s WHERE s.status = 'ACTIVE' ORDER BY s.createdAt DESC")
    List<Scheme> findActiveSchemes();

    Long countByStatus(SchemeStatus status);
}