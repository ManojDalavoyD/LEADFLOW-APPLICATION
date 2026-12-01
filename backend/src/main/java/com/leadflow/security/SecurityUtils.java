package com.leadflow.security;

import com.leadflow.common.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Helper to access the currently authenticated {@link LeadFlowUserDetails}.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static LeadFlowUserDetails currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LeadFlowUserDetails userDetails)) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required");
        }
        return userDetails;
    }
}
