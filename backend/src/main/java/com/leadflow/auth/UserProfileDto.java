package com.leadflow.auth;

import com.leadflow.user.Role;
import com.leadflow.user.User;
import java.time.Instant;

/**
 * Safe authenticated employee profile projection (never exposes password hashes).
 */
public record UserProfileDto(
        Long id,
        String fullName,
        String email,
        String phone,
        Role role,
        boolean active,
        Instant createdAt
) {
    public static UserProfileDto from(User user) {
        return new UserProfileDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt()
        );
    }
}
