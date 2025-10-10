package com.grampanchayat.erp.service;

import com.grampanchayat.erp.dto.response.UserProfileResponse;
import com.grampanchayat.erp.entity.User;
import jakarta.transaction.Transactional;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;

public interface UserService {
    UserProfileResponse getUserProfile(Long userId);
    UserProfileResponse updateUserProfile(Long userId, User user);
    List<UserProfileResponse> getAllUsers();
    List<UserProfileResponse> getUsersByRole(String roleName);
    UserProfileResponse updateUserRoles(Long userId, List<String> roles);
    void deactivateUser(Long userId);
    void activateUser(Long userId);
    Long getTotalUsersCount();
    List<Object> getUsersCountByRole(String roleName);

    @Transactional
    UserDetails loadUserByUsername(String aadhaarNumber) throws UsernameNotFoundException;
}