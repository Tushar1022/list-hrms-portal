package com.grampanchayat.erp.service.Impl;

import com.grampanchayat.erp.dto.request.BillGenerateRequest;
import com.grampanchayat.erp.entity.*;
import com.grampanchayat.erp.repository.BillRepository;
import com.grampanchayat.erp.repository.PropertyRepository;
import com.grampanchayat.erp.repository.TaxTypeRepository;
import com.grampanchayat.erp.repository.UserRepository;
import com.grampanchayat.erp.service.BillService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

@Service
public class BillServiceImpl implements BillService {

    @Autowired
    private BillRepository billRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PropertyRepository propertyRepository;

    @Autowired
    private TaxTypeRepository taxTypeRepository;

    @Override
    public Bill generateBill(BillGenerateRequest request, Long officialId) {
        User resident = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Property property = propertyRepository.findById(request.getPropertyId())
                .orElseThrow(() -> new RuntimeException("Property not found"));

        TaxType taxType = taxTypeRepository.findById(request.getTaxTypeId())
                .orElseThrow(() -> new RuntimeException("Tax type not found"));

        User official = userRepository.findById(officialId)
                .orElseThrow(() -> new RuntimeException("Official not found"));

        // Generate unique bill number
        String billNumber = generateBillNumber();

        Bill bill = new Bill();
        bill.setBillNumber(billNumber);
        bill.setProperty(property);
        bill.setUser(resident);
        bill.setTaxType(taxType);
        bill.setAmount(request.getAmount());
        bill.setDueDate(LocalDateTime.now().plusDays(30)); // 30 days from now
        bill.setBillDate(LocalDateTime.now());
        bill.setGeneratedBy(official);
        bill.setStatus(BillStatus.PENDING);

        return billRepository.save(bill);
    }

    @Override
    public Bill getBillById(Long billId) {
        return billRepository.findById(billId)
                .orElseThrow(() -> new RuntimeException("Bill not found"));
    }

    @Override
    public List<Bill> getBillsByUser(Long userId) {
        return billRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Override
    public Page<Bill> getBillsByVillage(Long villageId, Pageable pageable) {
        return billRepository.findByPropertyVillageId(villageId, pageable);
    }

    @Override
    public Bill updateBillStatus(Long billId, String status) {
        Bill bill = billRepository.findById(billId)
                .orElseThrow(() -> new RuntimeException("Bill not found"));

        BillStatus billStatus = BillStatus.valueOf(status.toUpperCase());
        bill.setStatus(billStatus);

        return billRepository.save(bill);
    }

    @Override
    public BigDecimal getTotalPendingAmountByUser(Long userId) {
        BigDecimal amount = billRepository.getTotalPendingAmountByUserId(userId);
        return amount != null ? amount : BigDecimal.ZERO;
    }

    @Override
    public Long getPendingBillsCountByUser(Long userId) {
        return (long) billRepository.findByUserIdAndStatus(userId, BillStatus.PENDING).size();
    }

    @Override
    public List<Bill> getOverdueBills() {
        return billRepository.findOverdueBills(LocalDateTime.now());
    }

    private String generateBillNumber() {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String random = String.valueOf(new Random().nextInt(1000));
        return "BILL-" + timestamp + "-" + random;
    }
}