package com.grampanchayat.erp.security;

import com.grampanchayat.erp.entity.User;
import com.grampanchayat.erp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * This is the SECURITY service that loads user details for Spring Security authentication
 * It implements UserDetailsService interface for Spring Security
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    /**
     * This method is called by Spring Security during authentication
     * It loads user by Aadhaar number (which is used as username)
     */
    @Override
    @Transactional
    public UserDetails loadUserByUsername(String aadhaarNumber) throws UsernameNotFoundException {
        User user = userRepository.findByAadhaarNumber(aadhaarNumber)
                .orElseThrow(() -> new UsernameNotFoundException("User Not Found with Aadhaar: " + aadhaarNumber));

        return UserDetailsImpl.build(user);
    }

    /**
     * Additional method to load user by mobile number (optional)
     */
    @Transactional
    public UserDetails loadUserByMobileNumber(String mobileNumber) throws UsernameNotFoundException {
        User user = userRepository.findByMobileNumber(mobileNumber)
                .orElseThrow(() -> new UsernameNotFoundException("User Not Found with Mobile: " + mobileNumber));

        return UserDetailsImpl.build(user);
    }

    /**
     * Additional method to load user by ID (optional)
     */
    @Transactional
    public UserDetails loadUserById(Long id) throws UsernameNotFoundException {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UsernameNotFoundException("User Not Found with ID: " + id));

        return UserDetailsImpl.build(user);
    }
}