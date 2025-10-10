//package com.grampanchayat.erp.service.Impl;
//
//import com.grampanchayat.erp.dto.response.*;
//import com.grampanchayat.erp.entity.*;
//import com.grampanchayat.erp.repository.*;
//import com.grampanchayat.erp.service.DashboardService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.stereotype.Service;
//
//import java.math.BigDecimal;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.stream.Collectors;
//
//@Service
//public class DashboardServiceImpl implements DashboardService {
//
//    @Autowired
//    private UserRepository userRepository;
//
//    @Autowired
//    private NoticeRepository noticeRepository;
//
//    @Autowired
//    private BillRepository billRepository;
//
//    @Autowired
//    private PaymentRepository paymentRepository;
//
//    @Autowired
//    private ComplaintRepository complaintRepository;
//
//    @Autowired
//    private SchemeRepository schemeRepository;
//
//    @Override
//    public DashboardResponse getResidentDashboard(Long userId) {
//        DashboardResponse response = new DashboardResponse();
//
//        // Get user profile
//        User user = userRepository.findById(userId).orElseThrow();
//        UserProfileResponse userProfile = convertToUserProfileResponse(user);
//        response.setUserProfile(userProfile);
//
//        // Get statistics
//        response.setTotalNotices(noticeRepository.countByIsActiveTrue());
//        response.setTotalBills(billRepository.countByStatus(BillStatus.PENDING));
//
//        BigDecimal pendingAmount = billRepository.getTotalPendingAmountByUser(userId);
//        response.setTotalPendingAmount(pendingAmount != null ? pendingAmount : BigDecimal.ZERO);
//
//        response.setPendingComplaints(complaintRepository.countPendingComplaintsByUser(userId));
//        response.setTotalPayments(paymentRepository.countByUserId(userId));
//
//        // Get recent activities
//        response.setRecentNotices(getRecentNotices());
//        response.setRecentBills(getRecentBillsByUser(userId));
//        response.setRecentComplaints(getRecentComplaintsByUser(userId));
//
//        return response;
//    }
//
//    @Override
//    public DashboardResponse getOfficialDashboard(Long officialId) {
//        DashboardResponse response = new DashboardResponse();
//
//        // Get user profile
//        User user = userRepository.findById(officialId).orElseThrow();
//        UserProfileResponse userProfile = convertToUserProfileResponse(user);
//        response.setUserProfile(userProfile);
//
//        // Get statistics for official
//        response.setTotalResidents(userRepository.countByRole(ERole.ROLE_RESIDENT));
//        response.setPendingComplaintsCount(complaintRepository.countPendingComplaints());
//
//        Long villageId = user.getVillage() != null ? user.getVillage().getId() : null;
//        if (villageId != null) {
//            response.setTotalGeneratedBills(billRepository.countByVillageId(villageId));
//        }
//
//        response.setTotalNotices(noticeRepository.countByIsActiveTrue());
//
//        // Get recent activities
//        response.setRecentNotices(getRecentNotices());
//        response.setRecentComplaints(getRecentComplaints());
//
//        return response;
//    }
//
//    @Override
//    public DashboardResponse getAdminDashboard() {
//        DashboardResponse response = new DashboardResponse();
//
//        // Get statistics for admin
//        response.setTotalUsers(userRepository.count());
//        response.setTotalOfficials(userRepository.countByRole(Role.ERole.ROLE_OFFICIAL));
//
//        // User statistics by role
//        Map<String, Long> userStats = new HashMap<>();
//        userStats.put("RESIDENT", userRepository.countByRole(Role.ERole.ROLE_RESIDENT));
//        userStats.put("OFFICIAL", userRepository.countByRole(Role.ERole.ROLE_OFFICIAL));
//        userStats.put("ADMIN", userRepository.countByRole(Role.ERole.ROLE_ADMIN));
//        response.setUserStats(userStats);
//
//        response.setTotalNotices(noticeRepository.countByIsActiveTrue());
//        response.setPendingComplaintsCount(complaintRepository.countPendingComplaints());
//
//        // Get recent activities
//        response.setRecentNotices(getRecentNotices());
//        response.setRecentComplaints(getRecentComplaints());
//
//        return response;
//    }
//
//    private UserProfileResponse convertToUserProfileResponse(User user) {
//        UserProfileResponse profile = new UserProfileResponse();
//        profile.setId(user.getId());
//        profile.setAadhaarNumber(user.getAadhaarNumber());
//        profile.setMobileNumber(user.getMobileNumber());
//        profile.setEmail(user.getEmail());
//        profile.setFullName(user.getFullName());
//        profile.setDateOfBirth(user.getDateOfBirth().atStartOfDay());
//        profile.setGender(user.getGender());
//        profile.setAddress(user.getAddress());
//        profile.setIsVerified(user.getIsVerified());
//        profile.setCreatedAt(user.getCreatedAt());
//
//        // Convert roles
//        List<String> roles = user.getRoles().stream()
//                .map(role -> role.getName().name())
//                .collect(Collectors.toList());
//        profile.setRoles(roles);
//
//        // Convert village
//        if (user.getVillage() != null) {
//            VillageResponse villageResponse = new VillageResponse();
//            villageResponse.setId(user.getVillage().getId());
//            villageResponse.setName(user.getVillage().getName());
//            villageResponse.setCode(user.getVillage().getCode());
//            villageResponse.setDistrict(user.getVillage().getDistrict());
//            villageResponse.setState(user.getVillage().getState());
//            profile.setVillage(villageResponse);
//        }
//
//        return profile;
//    }
//
//    private List<NoticeResponse> getRecentNotices() {
//        return noticeRepository.findActiveNotices(java.time.LocalDateTime.now())
//                .stream()
//                .limit(5)
//                .map(this::convertToNoticeResponse)
//                .collect(Collectors.toList());
//    }
//
//    private List<BillResponse> getRecentBillsByUser(Long userId) {
//        return billRepository.findByUserIdOrderByCreatedAtDesc(userId)
//                .stream()
//                .limit(5)
//                .map(this::convertToBillResponse)
//                .collect(Collectors.toList());
//    }
//
//    private List<ComplaintResponse> getRecentComplaintsByUser(Long userId) {
//        return complaintRepository.findByUserIdOrderByCreatedAtDesc(userId)
//                .stream()
//                .limit(5)
//                .map(this::convertToComplaintResponse)
//                .collect(Collectors.toList());
//    }
//
//    private List<ComplaintResponse> getRecentComplaints() {
//        return complaintRepository.findAll()
//                .stream()
//                .limit(5)
//                .map(this::convertToComplaintResponse)
//                .collect(Collectors.toList());
//    }
//
//    private NoticeResponse convertToNoticeResponse(Notice notice) {
//        NoticeResponse response = new NoticeResponse();
//        response.setId(notice.getId());
//        response.setTitle(notice.getTitle());
//        response.setNoticeType(notice.getNoticeType());
//        response.setCreatedAt(notice.getCreatedAt().toString());
//        return response;
//    }
//
//    private BillResponse convertToBillResponse(Bill bill) {
//        BillResponse response = new BillResponse();
//        response.setId(bill.getId());
//        response.setBillNumber(bill.getBillNumber());
//        response.setAmount(bill.getAmount());
//        response.setStatus(bill.getStatus().name());
//        response.setDueDate(bill.getDueDate().toString());
//        return response;
//    }
//
//    private ComplaintResponse convertToComplaintResponse(Complaint complaint) {
//        ComplaintResponse response = new ComplaintResponse();
//        response.setId(complaint.getId());
//        response.setComplaintNumber(complaint.getComplaintNumber());
//        response.setTitle(complaint.getTitle());
//        response.setStatus(complaint.getStatus().name());
//        response.setCreatedAt(complaint.getCreatedAt().toString());
//        return response;
//    }
//}

//package com.grampanchayat.erp.service.Impl;
//
//import com.grampanchayat.erp.dto.response.*;
//import com.grampanchayat.erp.entity.*;
//import com.grampanchayat.erp.repository.*;
//import com.grampanchayat.erp.service.DashboardService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.stereotype.Service;
//
//import java.math.BigDecimal;
//import java.time.LocalDateTime;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.stream.Collectors;
//
//@Service
//public class DashboardServiceImpl implements DashboardService {
//
//    @Autowired
//    private UserRepository userRepository;
//
//    @Autowired
//    private NoticeRepository noticeRepository;
//
//    @Autowired
//    private BillRepository billRepository;
//
//    @Autowired
//    private PaymentRepository paymentRepository;
//
//    @Autowired
//    private ComplaintRepository complaintRepository;
//
//    @Autowired
//    private SchemeRepository schemeRepository;
//
//    @Override
//    public DashboardResponse getResidentDashboard(Long userId) {
//        DashboardResponse response = new DashboardResponse();
//
//        // Get user profile
//        User user = userRepository.findById(userId).orElseThrow();
//        UserProfileResponse userProfile = convertToUserProfileResponse(user);
//        response.setUserProfile(userProfile);
//
//        // Get statistics
//        response.setTotalNotices(noticeRepository.countByIsActiveTrue());
//
//        Long totalBills = billRepository.countByUserIdAndStatus(userId, BillStatus.PENDING);
//        response.setTotalBills(totalBills != null ? totalBills : 0L);
//
//        BigDecimal pendingAmount = billRepository.getTotalPendingAmountByUserId(userId);
//        response.setTotalPendingAmount(pendingAmount != null ? pendingAmount : BigDecimal.ZERO);
//
//        Long pendingComplaints = complaintRepository.countByUserIdAndStatusIn(userId,
//                List.of(ComplaintStatus.OPEN, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS));
//        response.setPendingComplaints(pendingComplaints != null ? pendingComplaints : 0L);
//
//        Long totalPayments = paymentRepository.countByUserId(userId);
//        response.setTotalPayments(totalPayments != null ? totalPayments : 0L);
//
//        // Get recent activities
//        response.setRecentNotices(getRecentNotices());
//        response.setRecentBills(getRecentBillsByUser(userId));
//        response.setRecentComplaints(getRecentComplaintsByUser(userId));
//
//        return response;
//    }
//
//    @Override
//    public DashboardResponse getOfficialDashboard(Long officialId) {
//        DashboardResponse response = new DashboardResponse();
//
//        // Get user profile
//        User user = userRepository.findById(officialId).orElseThrow();
//        UserProfileResponse userProfile = convertToUserProfileResponse(user);
//        response.setUserProfile(userProfile);
//
//        // Get statistics for official
//        Long totalResidents = userRepository.countByRoleName(ERole.ROLE_RESIDENT);
//        response.setTotalResidents(totalResidents != null ? totalResidents : 0L);
//
//        Long pendingComplaintsCount = complaintRepository.countByStatusIn(
//                List.of(ComplaintStatus.OPEN, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS));
//        response.setPendingComplaintsCount(pendingComplaintsCount != null ? pendingComplaintsCount : 0L);
//
//        Long villageId = user.getVillage() != null ? user.getVillage().getId() : null;
//        if (villageId != null) {
//            Long totalGeneratedBills = billRepository.countByPropertyVillageId(villageId);
//            response.setTotalGeneratedBills(totalGeneratedBills != null ? totalGeneratedBills : 0L);
//        }
//
//        response.setTotalNotices(noticeRepository.countByIsActiveTrue());
//
//        // Get recent activities
//        response.setRecentNotices(getRecentNotices());
//        response.setRecentComplaints(getRecentComplaints());
//
//        return response;
//    }
//
//    @Override
//    public DashboardResponse getAdminDashboard() {
//        DashboardResponse response = new DashboardResponse();
//
//        // Get statistics for admin
//        response.setTotalUsers(userRepository.count());
//
//        Long totalOfficials = userRepository.countByRoleName(ERole.ROLE_OFFICIAL);
//        response.setTotalOfficials(totalOfficials != null ? totalOfficials : 0L);
//
//        // User statistics by role
//        Map<String, Long> userStats = new HashMap<>();
//        userStats.put("RESIDENT", userRepository.countByRoleName(ERole.ROLE_RESIDENT));
//        userStats.put("OFFICIAL", userRepository.countByRoleName(ERole.ROLE_OFFICIAL));
//        userStats.put("ADMIN", userRepository.countByRoleName(ERole.ROLE_ADMIN));
//        response.setUserStats(userStats);
//
//        response.setTotalNotices(noticeRepository.countByIsActiveTrue());
//
//        Long pendingComplaintsCount = complaintRepository.countByStatusIn(
//                List.of(ComplaintStatus.OPEN, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS));
//        response.setPendingComplaintsCount(pendingComplaintsCount != null ? pendingComplaintsCount : 0L);
//
//        // Get recent activities
//        response.setRecentNotices(getRecentNotices());
//        response.setRecentComplaints(getRecentComplaints());
//
//        return response;
//    }
//
//    // ... rest of the helper methods remain the same
//    private UserProfileResponse convertToUserProfileResponse(User user) {
//        UserProfileResponse profile = new UserProfileResponse();
//        profile.setId(user.getId());
//        profile.setAadhaarNumber(user.getAadhaarNumber());
//        profile.setMobileNumber(user.getMobileNumber());
//        profile.setEmail(user.getEmail());
//        profile.setFullName(user.getFullName());
//        profile.setDateOfBirth(user.getDateOfBirth().atStartOfDay());
//        profile.setGender(user.getGender());
//        profile.setAddress(user.getAddress());
//        profile.setIsVerified(user.getIsVerified());
//        profile.setCreatedAt(user.getCreatedAt());
//
//        // Convert roles
//        List<String> roles = user.getRoles().stream()
//                .map(role -> role.getName().name())
//                .collect(Collectors.toList());
//        profile.setRoles(roles);
//
//        // Convert village
//        if (user.getVillage() != null) {
//            VillageResponse villageResponse = new VillageResponse();
//            villageResponse.setId(user.getVillage().getId());
//            villageResponse.setName(user.getVillage().getName());
//            villageResponse.setCode(user.getVillage().getCode());
//            villageResponse.setDistrict(user.getVillage().getDistrict());
//            villageResponse.setState(user.getVillage().getState());
//            profile.setVillage(villageResponse);
//        }
//
//        return profile;
//    }
//
//    private List<NoticeResponse> getRecentNotices() {
//        return noticeRepository.findByIsActiveTrueOrderByCreatedAtDesc()
//                .stream()
//                .limit(5)
//                .map(this::convertToNoticeResponse)
//                .collect(Collectors.toList());
//    }
//
//    private List<BillResponse> getRecentBillsByUser(Long userId) {
//        return billRepository.findByUserIdOrderByCreatedAtDesc(userId)
//                .stream()
//                .limit(5)
//                .map(this::convertToBillResponse)
//                .collect(Collectors.toList());
//    }
//
//    private List<ComplaintResponse> getRecentComplaintsByUser(Long userId) {
//        return complaintRepository.findByUserIdOrderByCreatedAtDesc(userId)
//                .stream()
//                .limit(5)
//                .map(this::convertToComplaintResponse)
//                .collect(Collectors.toList());
//    }
//
//    private List<ComplaintResponse> getRecentComplaints() {
//        return complaintRepository.findAllByOrderByCreatedAtDesc()
//                .stream()
//                .limit(5)
//                .map(this::convertToComplaintResponse)
//                .collect(Collectors.toList());
//    }
//
//    private NoticeResponse convertToNoticeResponse(Notice notice) {
//        NoticeResponse response = new NoticeResponse();
//        response.setId(notice.getId());
//        response.setTitle(notice.getTitle());
//        response.setNoticeType(notice.getNoticeType());
//        response.setCreatedAt(notice.getCreatedAt().toString());
//        return response;
//    }
//
//    private BillResponse convertToBillResponse(Bill bill) {
//        BillResponse response = new BillResponse();
//        response.setId(bill.getId());
//        response.setBillNumber(bill.getBillNumber());
//        response.setAmount(bill.getAmount());
//        response.setStatus(bill.getStatus().name());
//        response.setDueDate(bill.getDueDate() != null ? bill.getDueDate().toString() : "");
//        return response;
//    }
//
//    private ComplaintResponse convertToComplaintResponse(Complaint complaint) {
//        ComplaintResponse response = new ComplaintResponse();
//        response.setId(complaint.getId());
//        response.setComplaintNumber(complaint.getComplaintNumber());
//        response.setTitle(complaint.getTitle());
//        response.setStatus(complaint.getStatus().name());
//        response.setCreatedAt(complaint.getCreatedAt().toString());
//        return response;
//    }
//}

package com.grampanchayat.erp.service.Impl;

import com.grampanchayat.erp.dto.response.*;
import com.grampanchayat.erp.entity.*;
import com.grampanchayat.erp.repository.*;
import com.grampanchayat.erp.service.DashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DashboardServiceImpl implements DashboardService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NoticeRepository noticeRepository;

    @Autowired
    private BillRepository billRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private SchemeRepository schemeRepository;

    @Override
    public DashboardResponse getResidentDashboard(Long userId) {
        DashboardResponse response = new DashboardResponse();

        // Get user profile
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        UserProfileResponse userProfile = convertToUserProfileResponse(user);
        response.setUserProfile(userProfile);

        // Get statistics
        response.setTotalNotices(noticeRepository.countByIsActiveTrue());

        Long totalBills = billRepository.countByUserIdAndStatus(userId, BillStatus.PENDING);
        response.setTotalBills(totalBills != null ? totalBills : 0L);

        BigDecimal pendingAmount = billRepository.getTotalPendingAmountByUserId(userId);
        response.setTotalPendingAmount(pendingAmount != null ? pendingAmount : BigDecimal.ZERO);

        List<ComplaintStatus> pendingStatuses = Arrays.asList(
                ComplaintStatus.OPEN, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS
        );
        Long pendingComplaints = complaintRepository.countByUserIdAndStatusIn(userId, pendingStatuses);
        response.setPendingComplaints(pendingComplaints != null ? pendingComplaints : 0L);

        Long totalPayments = paymentRepository.countByUserId(userId);
        response.setTotalPayments(totalPayments != null ? totalPayments : 0L);

        // Get recent activities
        response.setRecentNotices(getRecentNotices());
        response.setRecentBills(getRecentBillsByUser(userId));
        response.setRecentComplaints(getRecentComplaintsByUser(userId));

        return response;
    }

    @Override
    public DashboardResponse getOfficialDashboard(Long officialId) {
        DashboardResponse response = new DashboardResponse();

        // Get user profile
        User user = userRepository.findById(officialId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        UserProfileResponse userProfile = convertToUserProfileResponse(user);
        response.setUserProfile(userProfile);

        // Get statistics for official
        Long totalResidents = userRepository.countByRoleName(ERole.ROLE_RESIDENT);
        response.setTotalResidents(totalResidents != null ? totalResidents : 0L);

        List<ComplaintStatus> pendingStatuses = Arrays.asList(
                ComplaintStatus.OPEN, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS
        );
        Long pendingComplaintsCount = complaintRepository.countByStatusIn(pendingStatuses);
        response.setPendingComplaintsCount(pendingComplaintsCount != null ? pendingComplaintsCount : 0L);

        Long villageId = user.getVillage() != null ? user.getVillage().getId() : null;
        if (villageId != null) {
            Long totalGeneratedBills = billRepository.countByPropertyVillageId(villageId);
            response.setTotalGeneratedBills(totalGeneratedBills != null ? totalGeneratedBills : 0L);
        } else {
            response.setTotalGeneratedBills(0L);
        }

        response.setTotalNotices(noticeRepository.countByIsActiveTrue());

        // Get recent activities
        response.setRecentNotices(getRecentNotices());
        response.setRecentComplaints(getRecentComplaints());

        return response;
    }

    @Override
    public DashboardResponse getAdminDashboard() {
        DashboardResponse response = new DashboardResponse();

        // Get statistics for admin
        response.setTotalUsers(userRepository.count());

        Long totalOfficials = userRepository.countByRoleName(ERole.ROLE_OFFICIAL);
        response.setTotalOfficials(totalOfficials != null ? totalOfficials : 0L);

        // User statistics by role
        Map<String, Long> userStats = new HashMap<>();
        userStats.put("RESIDENT", userRepository.countByRoleName(ERole.ROLE_RESIDENT));
        userStats.put("OFFICIAL", userRepository.countByRoleName(ERole.ROLE_OFFICIAL));
        userStats.put("ADMIN", userRepository.countByRoleName(ERole.ROLE_ADMIN));
        response.setUserStats(userStats);

        response.setTotalNotices(noticeRepository.countByIsActiveTrue());

        List<ComplaintStatus> pendingStatuses = Arrays.asList(
                ComplaintStatus.OPEN, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS
        );
        Long pendingComplaintsCount = complaintRepository.countByStatusIn(pendingStatuses);
        response.setPendingComplaintsCount(pendingComplaintsCount != null ? pendingComplaintsCount : 0L);

        // Get recent activities
        response.setRecentNotices(getRecentNotices());
        response.setRecentComplaints(getRecentComplaints());

        return response;
    }

    private UserProfileResponse convertToUserProfileResponse(User user) {
        UserProfileResponse profile = new UserProfileResponse();
        profile.setId(user.getId());
        profile.setAadhaarNumber(user.getAadhaarNumber());
        profile.setMobileNumber(user.getMobileNumber());
        profile.setEmail(user.getEmail());
        profile.setFullName(user.getFullName());
        profile.setDateOfBirth(user.getDateOfBirth().atStartOfDay());
        profile.setGender(user.getGender());
        profile.setAddress(user.getAddress());
        profile.setIsVerified(user.getIsVerified());
        profile.setCreatedAt(user.getCreatedAt());

        // Convert roles
        List<String> roles = user.getRoles().stream()
                .map(role -> role.getName().name())
                .collect(Collectors.toList());
        profile.setRoles(roles);

        // Convert village
        if (user.getVillage() != null) {
            VillageResponse villageResponse = new UserProfileResponse().getVillage();
            villageResponse.setId(user.getVillage().getId());
            villageResponse.setName(user.getVillage().getName());
            villageResponse.setCode(user.getVillage().getCode());
            villageResponse.setDistrict(user.getVillage().getDistrict());
            villageResponse.setState(user.getVillage().getState());
            profile.setVillage(villageResponse);
        }
        return profile;
    }

    private List<NoticeResponse> getRecentNotices() {
        return noticeRepository.findByIsActiveTrueOrderByCreatedAtDesc()
                .stream()
                .limit(5)
                .map(this::convertToNoticeResponse)
                .collect(Collectors.toList());
    }

    private List<BillResponse> getRecentBillsByUser(Long userId) {
        return billRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .limit(5)
                .map(this::convertToBillResponse)
                .collect(Collectors.toList());
    }

    private List<ComplaintResponse> getRecentComplaintsByUser(Long userId) {
        return complaintRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .limit(5)
                .map(this::convertToComplaintResponse)
                .collect(Collectors.toList());
    }

    private List<ComplaintResponse> getRecentComplaints() {
        return complaintRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .limit(5)
                .map(this::convertToComplaintResponse)
                .collect(Collectors.toList());
    }

    private NoticeResponse convertToNoticeResponse(Notice notice) {
        NoticeResponse response = new NoticeResponse();
        response.setId(notice.getId());
        response.setTitle(notice.getTitle());
        response.setNoticeType(notice.getNoticeType());
        response.setCreatedAt(notice.getCreatedAt().toString());
        return response;
    }

    private BillResponse convertToBillResponse(Bill bill) {
        BillResponse response = new BillResponse();
        response.setId(bill.getId());
        response.setBillNumber(bill.getBillNumber());
        response.setAmount(bill.getAmount());
        response.setStatus(bill.getStatus().name());
        response.setDueDate(bill.getDueDate() != null ? bill.getDueDate().toString() : "");
        return response;
    }

    private ComplaintResponse convertToComplaintResponse(Complaint complaint) {
        ComplaintResponse response = new ComplaintResponse();
        response.setId(complaint.getId());
        response.setComplaintNumber(complaint.getComplaintNumber());
        response.setTitle(complaint.getTitle());
        response.setStatus(complaint.getStatus().name());
        response.setCreatedAt(complaint.getCreatedAt().toString());
        return response;
    }
}