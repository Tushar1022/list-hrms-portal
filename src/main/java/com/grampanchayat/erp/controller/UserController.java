package com.grampanchayat.erp.controller;

import com.grampanchayat.erp.dto.response.ApiResponse;
import com.grampanchayat.erp.dto.response.UserProfileResponse;
import com.grampanchayat.erp.entity.User;
import com.grampanchayat.erp.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*", maxAge = 3600)
public class UserController {

    @Autowired
    private UserService userService;

    @GetMapping("/profile")
    public ResponseEntity<UserProfileResponse> getUserProfile(@RequestParam Long userId) {
        UserProfileResponse response = userService.getUserProfile(userId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/profile")
    public ResponseEntity<UserProfileResponse> updateUserProfile(@RequestParam Long userId,
                                                                 @RequestBody User user) {
        UserProfileResponse response = userService.updateUserProfile(userId, user);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UserProfileResponse>> getAllUsers() {
        List<UserProfileResponse> users = userService.getAllUsers();
        return ResponseEntity.ok(users);
    }

    @GetMapping("/by-role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UserProfileResponse>> getUsersByRole(@RequestParam String role) {
        List<UserProfileResponse> users = userService.getUsersByRole(role);
        return ResponseEntity.ok(users);
    }

    @PutMapping("/{userId}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserProfileResponse> updateUserRoles(@PathVariable Long userId,
                                                               @RequestBody List<String> roles) {
        UserProfileResponse response = userService.updateUserRoles(userId, roles);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{userId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse> deactivateUser(@PathVariable Long userId) {
        userService.deactivateUser(userId);
        return ResponseEntity.ok(ApiResponse.success("User deactivated successfully"));
    }

    @PostMapping("/{userId}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse> activateUser(@PathVariable Long userId) {
        userService.activateUser(userId);
        return ResponseEntity.ok(ApiResponse.success("User activated successfully"));
    }

//    @GetMapping("/stats/count")
//    @PreAuthorize("hasRole('ADMIN')")
//    public ResponseEntity<ApiResponse> getUserStats() {
//        Long totalUsers = userService.getTotalUsersCount();
//        List<User> residents = userService.getUsersCountByRole("RESIDENT");
//        List<User> officials = userService.getUsersCountByRole("OFFICIAL");
//        List<User> admins = userService.getUsersCountByRole("ADMIN");
//
//        var stats = new Object() {
//            public final Long totalUsers = totalUsers;
//            public final Long residents = residents;
//            public final Long officials = officials;
//            public final Long admins = admins;
//        };
//
//        return ResponseEntity.ok(ApiResponse.success("User statistics", stats));
//    }
@GetMapping("/stats/count")
@PreAuthorize("hasRole('ADMIN')")
public ResponseEntity<ApiResponse> getUserStats() {
    Long totalUsers = userService.getTotalUsersCount();
    Long residentCount = (long) userService.getUsersCountByRole("RESIDENT").size();
    Long officialCount = (long) userService.getUsersCountByRole("OFFICIAL").size();
    Long adminCount = (long) userService.getUsersCountByRole("ADMIN").size();

    UserProfileResponse stats = new UserProfileResponse(totalUsers, residentCount, officialCount, adminCount);
    return ResponseEntity.ok(new ApiResponse(true, "User stats fetched", stats));
}
}