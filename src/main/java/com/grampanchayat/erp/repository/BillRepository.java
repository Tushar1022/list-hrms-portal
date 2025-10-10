package com.grampanchayat.erp.repository;
//
//import com.grampanchayat.erp.entity.Bill;
//import com.grampanchayat.erp.entity.BillStatus;
//import org.springframework.data.domain.Page;
//import org.springframework.data.domain.Pageable;
//import org.springframework.data.jpa.repository.JpaRepository;
//import org.springframework.data.jpa.repository.Query;
//import org.springframework.data.repository.query.Param;
//import org.springframework.stereotype.Repository;
//
//import java.math.BigDecimal;
//import java.time.LocalDateTime;
//import java.util.List;
//import java.util.Optional;
//
//@Repository
//public interface BillRepository extends JpaRepository<Bill, Long> {
//    List<Bill> findByUserIdOrderByCreatedAtDesc(Long userId);
//    List<Bill> findByUserIdAndStatus(Long userId, BillStatus status);
//
//    @Query("SELECT b FROM Bill b WHERE b.property.village.id = :villageId")
//    Page<Bill> findByPropertyVillageId(@Param("villageId") Long villageId, Pageable pageable);
//
//    Optional<Bill> findByIdAndUserId(Long id, Long userId);
//
//    @Query("SELECT COUNT(b) FROM Bill b WHERE b.status = :status")
//    Long countByStatus(@Param("status") BillStatus status);
//
//    @Query("SELECT COALESCE(SUM(b.amount), 0) FROM Bill b WHERE b.status = 'PENDING' AND b.user.id = :userId")
//    BigDecimal getTotalPendingAmountByUser(@Param("userId") Long userId);
//
//    @Query("SELECT b FROM Bill b WHERE b.status = 'PENDING' AND b.dueDate < :now")
//    List<Bill> findOverdueBills(@Param("now") LocalDateTime now);
//
//    @Query("SELECT COUNT(b) FROM Bill b WHERE b.property.village.id = :villageId")
//    Long countByVillageId(@Param("villageId") Long villageId);
//}


import com.grampanchayat.erp.entity.Bill;
import com.grampanchayat.erp.entity.BillStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillRepository extends JpaRepository<Bill, Long> {
    List<Bill> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Bill> findByUserIdAndStatus(Long userId, BillStatus status);

    @Query("SELECT b FROM Bill b WHERE b.property.village.id = :villageId")
    Page<Bill> findByPropertyVillageId(@Param("villageId") Long villageId, Pageable pageable);

    Optional<Bill> findByIdAndUserId(Long id, Long userId);

    @Query("SELECT COUNT(b) FROM Bill b WHERE b.status = :status")
    Long countByStatus(@Param("status") BillStatus status);

    @Query("SELECT COUNT(b) FROM Bill b WHERE b.user.id = :userId AND b.status = 'PENDING'")
    Long countByUserIdAndStatus(@Param("userId") Long userId, BillStatus pending);

    @Query("SELECT COALESCE(SUM(b.amount), 0) FROM Bill b WHERE b.status = 'PENDING' AND b.user.id = :userId")
    BigDecimal getTotalPendingAmountByUserId(@Param("userId") Long userId);

    @Query("SELECT b FROM Bill b WHERE b.status = 'PENDING' AND b.dueDate < :now")
    List<Bill> findOverdueBills(@Param("now") LocalDateTime now);

    @Query("SELECT COUNT(b) FROM Bill b WHERE b.property.village.id = :villageId")
    Long countByPropertyVillageId(@Param("villageId") Long villageId);
}