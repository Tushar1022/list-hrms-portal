package com.grampanchayat.erp.repository;

import com.grampanchayat.erp.entity.Complaint;
import com.grampanchayat.erp.entity.ComplaintStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    List<Complaint> findByUserIdOrderByCreatedAtDesc(Long userId);
    Page<Complaint> findByUserId(Long userId, Pageable pageable);

    @Query("SELECT c FROM Complaint c WHERE c.assignedTo.id = :officialId ORDER BY c.createdAt DESC")
    List<Complaint> findByAssignedToId(@Param("officialId") Long officialId);

    List<Complaint> findByStatus(ComplaintStatus status);

    @Query("SELECT COUNT(c) FROM Complaint c WHERE c.status IN :statuses")
    Long countByStatusIn(@Param("statuses") List<ComplaintStatus> statuses);

    @Query("SELECT COUNT(c) FROM Complaint c WHERE c.user.id = :userId AND c.status IN :statuses")
    Long countByUserIdAndStatusIn(@Param("userId") Long userId, @Param("statuses") List<ComplaintStatus> statuses);

    @Query("SELECT c FROM Complaint c WHERE c.village.id = :villageId ORDER BY c.createdAt DESC")
    Page<Complaint> findByVillageId(@Param("villageId") Long villageId, Pageable pageable);
    @Query("SELECT COUNT(c) FROM Complaint c WHERE c.status IN :statuses")
    Long countPendingComplaints(@Param("statuses") List<ComplaintStatus> statuses);
    List<Complaint> findAllByOrderByCreatedAtDesc();
}