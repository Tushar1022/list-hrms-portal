package com.grampanchayat.erp.controller;

import com.grampanchayat.erp.dto.request.BillGenerateRequest;
import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.entity.Bill;
import com.grampanchayat.erp.service.BillService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/bills")
@CrossOrigin(origins = "*", maxAge = 3600)
public class BillController {

    @Autowired
    private BillService billService;

    @PostMapping("/generate")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Bill> generateBill(@RequestBody BillGenerateRequest request,
                                             @RequestParam Long officialId) {
        Bill bill = billService.generateBill(request, officialId);
        return ResponseEntity.ok(bill);
    }

    @GetMapping("/my-bills")
    public ResponseEntity<List<Bill>> getUserBills(@RequestParam Long userId) {
        List<Bill> bills = billService.getBillsByUser(userId);
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Bill> getBillById(@PathVariable Long id) {
        Bill bill = billService.getBillById(id);
        return ResponseEntity.ok(bill);
    }

    @GetMapping("/village/{villageId}")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Page<Bill>> getBillsByVillage(
            @PathVariable Long villageId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Bill> bills = billService.getBillsByVillage(villageId, pageable);
        return ResponseEntity.ok(bills);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<Bill> updateBillStatus(@PathVariable Long id,
                                                 @RequestParam String status) {
        Bill bill = billService.updateBillStatus(id, status);
        return ResponseEntity.ok(bill);
    }

    @GetMapping("/user/{userId}/pending-amount")
    public ResponseEntity<ApiResponse> getPendingAmount(@PathVariable Long userId) {
        BigDecimal amount = billService.getTotalPendingAmountByUser(userId);
        return ResponseEntity.ok(ApiResponse.success("Pending amount", amount));
    }

    @GetMapping("/overdue")
    @PreAuthorize("hasRole('OFFICIAL') or hasRole('ADMIN')")
    public ResponseEntity<List<Bill>> getOverdueBills() {
        List<Bill> bills = billService.getOverdueBills();
        return ResponseEntity.ok(bills);
    }
// Later impl after checking the manual api testing
//    @GetMapping("/user/{userId}/stats")
//    public ResponseEntity<ApiResponse> getUserBillStats(@PathVariable Long userId) {
//        BigDecimal pendingAmount = billService.getTotalPendingAmountByUser(userId);
//        Long pendingBills = billService.getPendingBillsCountByUser(userId);
//
//        var stats = new Object() {
//            public final BigDecimal pendingAmount = pendingAmount;
//            public final Long pendingBills = pendingBills;
//        };
//
//        return ResponseEntity.ok(ApiResponse.success("Bill statistics", stats));
//    }
}