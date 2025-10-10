package com.grampanchayat.erp.repository;

import com.grampanchayat.erp.entity.OtpCode;
import com.grampanchayat.erp.entity.OtpType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface OtpRepository extends JpaRepository<OtpCode, Long> {
    Optional<OtpCode> findByMobileNumberAndOtpCodeAndOtpTypeAndIsUsedFalseAndExpiresAtAfter(
            String mobileNumber, String otpCode, OtpType otpType, LocalDateTime now);

    Optional<OtpCode> findTopByMobileNumberAndOtpTypeAndIsUsedFalseOrderByCreatedAtDesc(
            String mobileNumber, OtpType otpType);

    @Modifying
    @Query("UPDATE OtpCode o SET o.isUsed = true WHERE o.mobileNumber = :mobileNumber AND o.otpType = :otpType AND o.isUsed = false")
    void markAllAsUsed(@Param("mobileNumber") String mobileNumber, @Param("otpType") OtpType otpType);

    @Query("SELECT COUNT(o) FROM OtpCode o WHERE o.mobileNumber = :mobileNumber AND o.createdAt > :time")
    Long countByMobileNumberAndCreatedAtAfter(@Param("mobileNumber") String mobileNumber, @Param("time") LocalDateTime time);
}