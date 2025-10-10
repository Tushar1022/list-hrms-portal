package com.grampanchayat.erp.dto;

import com.grampanchayat.erp.entity.ERole;
import com.grampanchayat.erp.entity.Role;
import com.grampanchayat.erp.entity.User;
import com.grampanchayat.erp.entity.Village;
import com.grampanchayat.erp.repository.RoleRepository;
import com.grampanchayat.erp.repository.UserRepository;
import com.grampanchayat.erp.repository.VillageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private VillageRepository villageRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public Optional<User> findByAadhaarNumber(String aadhaarNumber) {
        return userRepository.findByAadhaarNumber(aadhaarNumber);
    }

    public Boolean existsByAadhaarNumber(String aadhaarNumber) {
        return userRepository.existsByAadhaarNumber(aadhaarNumber);
    }

    public Boolean existsByMobileNumber(String mobileNumber) {
        return userRepository.existsByMobileNumber(mobileNumber);
    }

    public User createUser(User user) {
        user.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));
        return userRepository.save(user);
    }

    public User registerUser(String aadhaarNumber, String mobileNumber, String fullName,
                             String password, String email, LocalDate dateOfBirth,
                             String gender, String address, Long villageId) throws Throwable {

        User user = new User(aadhaarNumber, mobileNumber, fullName, password);
        user.setEmail(email);
        user.setDateOfBirth(dateOfBirth);
        user.setGender(gender);
        user.setAddress(address);

        if (villageId != null) {
            Village village = (Village) villageRepository.findById(villageId)
                    .orElseThrow(() -> new RuntimeException("Village not found"));
            user.setVillage(village);
        }

        // Assign RESIDENT role by default
        Role residentRole = roleRepository.findByName(ERole.valueOf("RESIDENT"))
                .orElseThrow(() -> new RuntimeException("RESIDENT role not found"));
        user.getRoles().add(residentRole);

        return createUser(user);
    }

    public User updateUserProfile(Long userId, UserDTOs.UpdateProfileRequest request) throws Throwable {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (request.getEmail() != null) user.setEmail(request.getEmail());
        if (request.getFullName() != null) user.setFullName(request.getFullName());
        if (request.getDateOfBirth() != null)
            user.setDateOfBirth(LocalDate.parse(request.getDateOfBirth()));
        if (request.getGender() != null) user.setGender(request.getGender());
        if (request.getAddress() != null) user.setAddress(request.getAddress());

        if (request.getVillageId() != null) {
            Village village = (Village) villageRepository.findById(request.getVillageId())
                    .orElseThrow(() -> new RuntimeException("Village not found"));
            user.setVillage(village);
        }

        return userRepository.save(user);
    }

//    public List<UserDTOs.UserResponse> getAllUsers() {
//        return userRepository.findAll().stream()
//                .map(this::convertToUserResponse)
//                .collect(Collectors.toList());
//    }

//    public UserDTOs.UserResponse convertToUserResponse(User user) {
//        UserDTOs.UserResponse response = new UserDTOs.UserResponse();
//        response.setId(user.getId());
//        response.setAadhaarNumber(user.getAadhaarNumber());
//        response.setMobileNumber(user.getMobileNumber());
//        response.setEmail(user.getEmail());
//        response.setFullName(user.getFullName());
//        response.setDateOfBirth(user.getDateOfBirth() != null ? user.getDateOfBirth().toString() : null);
//        response.setGender(user.getGender());
//        response.setAddress(user.getAddress());
//        response.setIsVerified(user.getIsVerified());
//        response.setIsActive(user.getIsActive());
//        response.setCreatedAt(user.getCreatedAt());
//
//        if (user.getVillage() != null) {
//            response.setVillageId(user.getVillage().getId());
//            response.setVillageName(user.getVillage().getName());
//        }
//
//        Set<Role.ERole> roleNames = user.getRoles().stream()
//                .map(Role::getName)
//                .collect(Collectors.toSet());
//        response.setRoles(roleNames);
//
//        return response;
//    }

    public User updateUserRoles(Long userId, Set<String> roleNames) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Set<Role> roles = new HashSet<>();
        for (String roleName : roleNames) {
            Role role = roleRepository.findByName(ERole.valueOf(roleName))
                    .orElseThrow(() -> new RuntimeException("Role not found: " + roleName));
            roles.add(role);
        }

        user.setRoles(roles);
        return userRepository.save(user);
    }

    public void verifyUser(String aadhaarNumber) {
        User user = userRepository.findByAadhaarNumber(aadhaarNumber)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setIsVerified(true);
        userRepository.save(user);
    }
}