package com.grampanchayat.erp.repository;

import com.grampanchayat.erp.entity.Notice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NoticeRepository extends JpaRepository<Notice, Long> {
    List<Notice> findByIsActiveTrueOrderByCreatedAtDesc();

    @Query("SELECT n FROM Notice n WHERE n.isActive = true AND (n.startDate IS NULL OR n.startDate <= :now) AND (n.endDate IS NULL OR n.endDate >= :now) ORDER BY n.createdAt DESC")
    List<Notice> findActiveNotices(@Param("now") LocalDateTime now);

    Page<Notice> findByVillageId(Long villageId, Pageable pageable);

    @Query("SELECT n FROM Notice n WHERE n.village.id = :villageId AND n.isActive = true ORDER BY n.createdAt DESC")
    List<Notice> findByVillageIdAndActive(@Param("villageId") Long villageId);

    Long countByIsActiveTrue();
}