package com.leadflow.security;

import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads employee accounts by email for Spring Security authentication and JWT verification.
 */
@Service
public class LeadFlowUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public LeadFlowUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return new LeadFlowUserDetails(user);
    }
}
