//package com.grampanchayat.erp.repository;
//
//import com.grampanchayat.erp.entity.User;
//import com.grampanchayat.erp.entity.ERole;
//import org.springframework.data.jpa.repository.JpaRepository;
//import org.springframework.data.jpa.repository.Query;
//import org.springframework.data.repository.query.Param;
//import org.springframework.stereotype.Repository;
//
//import java.util.List;
//import java.util.Optional;
//
//@Repository
//public interface UserRepository extends JpaRepository<User, Long> {
//    Optional<User> findByAadhaarNumber(String aadhaarNumber);
//    Optional<User> findByMobileNumber(String mobileNumber);
//    Boolean existsByAadhaarNumber(String aadhaarNumber);
//    Boolean existsByMobileNumber(String mobileNumber);
//    Boolean existsByEmail(String email);
//    @Query("SELECT u FROM User u JOIN u.roles r WHERE r.roles = :role")
//    List<User> findByRole(@Param("role") ERole role);
//
//    @Query("SELECT u FROM User u JOIN u.roles r WHERE r.name = :role")
//    List<User> findByRoleName(@Param("role") ERole role);
//
//    @Query("SELECT u FROM User u JOIN u.roles r WHERE r.name = :role")
//    List<User> countByRole(@Param("role") ERole role);
//    @Query("SELECT COUNT(u) FROM User u WHERE u.role.name = :role")
//    Long countByRoleName(@Param("role") String role);
//
//    List<User> findByVillageId(Long villageId);
//
//    @Query("SELECT COUNT(u) FROM User u JOIN u.roles r WHERE r.name = :role")
//    Long countByRoleName(@Param("role") ERole role);
//
//    @Query("SELECT u FROM User u WHERE u.isActive = true AND u.isVerified = true")
//    List<User> findAllActiveUsers();
//
//    // Additional helpful methods
//    @Query("SELECT u FROM User u JOIN u.roles r WHERE r.name IN :roles")
//    List<User> findByRoleNames(@Param("roles") List<ERole> roles);
//
//    List<User> findByIsActiveTrue();
//    List<User> findByIsVerifiedTrue();
//}

package com.grampanchayat.erp.repository;

import com.grampanchayat.erp.entity.User;
import com.grampanchayat.erp.entity.ERole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // Basic CRUD operations
    Optional<User> findByAadhaarNumber(String aadhaarNumber);
    Optional<User> findByMobileNumber(String mobileNumber);
    Boolean existsByAadhaarNumber(String aadhaarNumber);
    Boolean existsByMobileNumber(String mobileNumber);
    Boolean existsByEmail(String email);

    // Find users by village
    List<User> findByVillageId(Long villageId);

    // Find active users
    List<User> findByIsActiveTrue();
    List<User> findByIsVerifiedTrue();

    // Find users by role using JOIN query - CORRECTED
    @Query("SELECT u FROM User u JOIN u.roles r WHERE r.name = :role")
    List<User> findByRoleName(@Param("role") ERole role);

    // Count users by role - CORRECTED
    @Query("SELECT COUNT(u) FROM User u JOIN u.roles r WHERE r.name = :role")
    Long countByRoleName(@Param("role") ERole role);

    // Find all active and verified users
    @Query("SELECT u FROM User u WHERE u.isActive = true AND u.isVerified = true")
    List<User> findAllActiveUsers();

    // Find users by multiple roles
    @Query("SELECT DISTINCT u FROM User u JOIN u.roles r WHERE r.name IN :roles")
    List<User> findByRoleNames(@Param("roles") List<ERole> roles);

    // Count users with specific status
    Long countByIsActiveTrue();
    Long countByIsVerifiedTrue();

    // Find users by name pattern
    List<User> findByFullNameContainingIgnoreCase(String name);

    // Find users by mobile number pattern
    List<User> findByMobileNumberContaining(String mobile);
}