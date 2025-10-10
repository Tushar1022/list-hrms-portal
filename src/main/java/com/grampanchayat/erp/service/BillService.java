package com.grampanchayat.erp.service;

import com.grampanchayat.erp.dto.request.BillGenerateRequest;
import com.grampanchayat.erp.entity.Bill;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

public interface BillService {
    Bill generateBill(BillGenerateRequest request, Long officialId);
    Bill getBillById(Long billId);
    List<Bill> getBillsByUser(Long userId);
    Page<Bill> getBillsByVillage(Long villageId, Pageable pageable);
    Bill updateBillStatus(Long billId, String status);
    BigDecimal getTotalPendingAmountByUser(Long userId);
    Long getPendingBillsCountByUser(Long userId);
    List<Bill> getOverdueBills();
}