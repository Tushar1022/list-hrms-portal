//package com.grampanchayat.erp.service.Impl;
//
//import com.grampanchayat.erp.dto.response.UserProfileResponse;
//import com.grampanchayat.erp.dto.response.VillageResponse;
//import com.grampanchayat.erp.entity.*;
//import com.grampanchayat.erp.repository.RoleRepository;
//import com.grampanchayat.erp.repository.UserRepository;
//import com.grampanchayat.erp.repository.VillageRepository;
//import com.grampanchayat.erp.service.UserService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.security.core.userdetails.UserDetails;
//import org.springframework.security.core.userdetails.UsernameNotFoundException;
//import org.springframework.stereotype.Service;
//
//import java.util.Collections;
//import java.util.List;
//import java.util.stream.Collectors;
//
///**
// * This is the BUSINESS service for user management operations
// * It handles user profiles, roles, activation, etc.
// */
//@Service
//public class UserServiceImpl implements UserService {
//
//    @Autowired
//    private UserRepository userRepository;
//
//    @Autowired
//    private RoleRepository roleRepository;
//
//    @Autowired
//    private VillageRepository villageRepository;
//
//    /**
//     * Get user profile by user ID
//     */
//    @Override
//    public UserProfileResponse getUserProfile(Long userId) {
//        User user = userRepository.findById(userId)
//                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));
//        return convertToUserProfileResponse(user);
//    }
//
//    /**
//     * Update user profile information
//     */
//    @Override
//    public UserProfileResponse updateUserProfile(Long userId, User updatedUser) {
//        User user = userRepository.findById(userId)
//                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));
//
//        // Update allowed fields - only update if new value is provided
//        if (updatedUser.getFullName() != null) {
//            user.setFullName(updatedUser.getFullName());
//        }
//        if (updatedUser.getEmail() != null) {
//            user.setEmail(updatedUser.getEmail());
//        }
//        if (updatedUser.getDateOfBirth() != null) {
//            user.setDateOfBirth(updatedUser.getDateOfBirth());
//        }
//        if (updatedUser.getGender() != null) {
//            user.setGender(updatedUser.getGender());
//        }
//        if (updatedUser.getAddress() != null) {
//            user.setAddress(updatedUser.getAddress());
//        }
//        if (updatedUser.getVillage() != null && updatedUser.getVillage().getId() != null) {
//            Village village = villageRepository.findById(updatedUser.getVillage().getId())
//                    .orElseThrow(() -> new RuntimeException("Village not found"));
//            user.setVillage(village);
//        }
//
//        User savedUser = userRepository.save(user);
//        return convertToUserProfileResponse(savedUser);
//    }
//
//    /**
//     * Get all users in the system (Admin only)
//     */
//    @Override
//    public List<UserProfileResponse> getAllUsers() {
//        return userRepository.findAll().stream()
//                .map(this::convertToUserProfileResponse)
//                .collect(Collectors.toList());
//    }
//
//    /**
//     * Get users by specific role
//     */
//    @Override
//    public List<UserProfileResponse> getUsersByRole(String roleName) {
//        // Convert string role to enum (add ROLE_ prefix if needed)
//        String roleEnumName = roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName.toUpperCase();
//        ERole role = ERole.valueOf(roleEnumName);
//
//        return userRepository.findByRoleName(role).stream()
//                .map(this::convertToUserProfileResponse)
//                .collect(Collectors.toList());
//    }
//
//    /**
//     * Update user roles (Admin only)
//     */
//    @Override
//    public UserProfileResponse updateUserRoles(Long userId, List<String> roleNames) {
//        User user = userRepository.findById(userId)
//                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));
//
//        // Clear existing roles
//        user.getRoles().clear();
//
//        // Add new roles
//        for (String roleName : roleNames) {
//            String roleEnumName = roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName.toUpperCase();
//            ERole roleEnum = ERole.valueOf(roleEnumName);
//            Role role = roleRepository.findByName(roleEnum)
//                    .orElseThrow(() -> new RuntimeException("Role not found: " + roleName));
//            user.getRoles().add(role);
//        }
//
//        User savedUser = userRepository.save(user);
//        return convertToUserProfileResponse(savedUser);
//    }
//
//    /**
//     * Deactivate a user account
//     */
//    @Override
//    public void deactivateUser(Long userId) {
//        User user = userRepository.findById(userId)
//                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));
//        user.setIsActive(false);
//        userRepository.save(user);
//    }
//
//    /**
//     * Activate a user account
//     */
//    @Override
//    public void activateUser(Long userId) {
//        User user = userRepository.findById(userId)
//                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));
//        user.setIsActive(true);
//        userRepository.save(user);
//    }
//
//    /**
//     * Get total number of users in the system
//     */
//    @Override
//    public Long getTotalUsersCount() {
//        return userRepository.count();
//    }
//
//    /**
//     * Get count of users by specific role
//     */
//    @Override
//    public List<Object> getUsersCountByRole(String roleName) {
//        String roleEnumName = roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName.toUpperCase();
//        ERole role = ERole.valueOf(roleEnumName);
//
//        Long count = userRepository.countByRoleName(role);
//        return Collections.singletonList(count != null ? count : 0L);
//    }
//
//    @Override
//    public UserDetails loadUserByUsername(String aadhaarNumber) throws UsernameNotFoundException {
//        return null;
//    }
//
//    /**
//     * Helper method to convert User entity to UserProfileResponse DTO
//     */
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
//        // Convert roles to string list
//        List<String> roles = user.getRoles().stream()
//                .map(role -> role.getName().name())
//                .collect(Collectors.toList());
//        profile.setRoles(roles);
//
//        // Convert village information if exists
//        if (user.getVillage() != null) {
//            VillageResponse villageResponse = new UserProfileResponse().getVillage();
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
//}

package com.grampanchayat.erp.service.Impl;

import com.grampanchayat.erp.dto.response.UserProfileResponse;
import com.grampanchayat.erp.dto.response.VillageResponse;
import com.grampanchayat.erp.entity.*;
import com.grampanchayat.erp.repository.RoleRepository;
import com.grampanchayat.erp.repository.UserRepository;
import com.grampanchayat.erp.repository.VillageRepository;
import com.grampanchayat.erp.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private VillageRepository villageRepository;

    @Override
    public UserProfileResponse getUserProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));
        return convertToUserProfileResponse(user);
    }

    @Override
    public UserProfileResponse updateUserProfile(Long userId, User updatedUser) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));

        // Update allowed fields
        if (updatedUser.getFullName() != null) {
            user.setFullName(updatedUser.getFullName());
        }
        if (updatedUser.getEmail() != null) {
            user.setEmail(updatedUser.getEmail());
        }
        if (updatedUser.getDateOfBirth() != null) {
            user.setDateOfBirth(updatedUser.getDateOfBirth());
        }
        if (updatedUser.getGender() != null) {
            user.setGender(updatedUser.getGender());
        }
        if (updatedUser.getAddress() != null) {
            user.setAddress(updatedUser.getAddress());
        }
        if (updatedUser.getVillage() != null && updatedUser.getVillage().getId() != null) {
            Village village = villageRepository.findById(updatedUser.getVillage().getId())
                    .orElseThrow(() -> new RuntimeException("Village not found"));
            user.setVillage(village);
        }

        User savedUser = userRepository.save(user);
        return convertToUserProfileResponse(savedUser);
    }

    @Override
    public List<UserProfileResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::convertToUserProfileResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<UserProfileResponse> getUsersByRole(String roleName) {
        // Convert string role to enum
        ERole role;
        try {
            if (roleName.startsWith("ROLE_")) {
                role = ERole.valueOf(roleName);
            } else {
                role = ERole.valueOf("ROLE_" + roleName.toUpperCase());
            }
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid role name: " + roleName);
        }

        return userRepository.findByRoleName(role).stream()
                .map(this::convertToUserProfileResponse)
                .collect(Collectors.toList());
    }

    @Override
    public UserProfileResponse updateUserRoles(Long userId, List<String> roleNames) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));

        // Clear existing roles
        user.getRoles().clear();

        // Add new roles
        for (String roleName : roleNames) {
            ERole roleEnum;
            try {
                if (roleName.startsWith("ROLE_")) {
                    roleEnum = ERole.valueOf(roleName);
                } else {
                    roleEnum = ERole.valueOf("ROLE_" + roleName.toUpperCase());
                }
            } catch (IllegalArgumentException e) {
                throw new RuntimeException("Invalid role name: " + roleName);
            }

            Role role = roleRepository.findByName(roleEnum)
                    .orElseThrow(() -> new RuntimeException("Role not found: " + roleName));
            user.getRoles().add(role);
        }

        User savedUser = userRepository.save(user);
        return convertToUserProfileResponse(savedUser);
    }

    @Override
    public void deactivateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));
        user.setIsActive(false);
        userRepository.save(user);
    }

    @Override
    public void activateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));
        user.setIsActive(true);
        userRepository.save(user);
    }

    @Override
    public Long getTotalUsersCount() {
        return userRepository.count();
    }

    @Override
    public List<Object> getUsersCountByRole(String roleName) {
        ERole role;
        try {
            if (roleName.startsWith("ROLE_")) {
                role = ERole.valueOf(roleName);
            } else {
                role = ERole.valueOf("ROLE_" + roleName.toUpperCase());
            }
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid role name: " + roleName);
        }

        Long count = userRepository.countByRoleName(role);
        return Collections.singletonList(count != null ? count : 0L);
    }

    @Override
    public UserDetails loadUserByUsername(String aadhaarNumber) throws UsernameNotFoundException {
        return null;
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

        // Convert roles to string list
        List<String> roles = user.getRoles().stream()
                .map(role -> role.getName().name())
                .collect(Collectors.toList());
        profile.setRoles(roles);

        // Convert village information if exists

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
}