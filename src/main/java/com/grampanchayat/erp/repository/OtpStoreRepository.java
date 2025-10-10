package com.grampanchayat.erp.repository;

import com.grampanchayat.erp.entity.OtpCode;
import com.grampanchayat.erp.entity.OtpCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface OtpStoreRepository extends JpaRepository<OtpCode, Long> {
    Optional<OtpCode> findByAadhaarNumberAndOtpCodeAndOtpTypeAndIsUsedFalseAndExpiresAtAfter(
            String aadhaarNumber, String otpCode, String otpType, LocalDateTime now);

    @Modifying
    @Query("UPDATE OtpStore o SET o.isUsed = true WHERE o.aadhaarNumber = :aadhaarNumber AND o.otpType = :otpType")
    void markAllOtpsAsUsed(@Param("aadhaarNumber") String aadhaarNumber, @Param("otpType") String otpType);

    long countByAadhaarNumberAndCreatedAtAfter(String aadhaarNumber, LocalDateTime since);
}