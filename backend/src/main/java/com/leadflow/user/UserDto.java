package com.leadflow.user;

import java.time.Instant;

/**
 * Safe employee representation returned by user management APIs.
 */
public record UserDto(
        Long id,
        String fullName,
        String email,
        String phone,
        Role role,
        Long managerId,
        String managerName,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static UserDto from(User user) {
        User manager = user.getManager();
        return new UserDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                manager != null ? manager.getId() : null,
                manager != null ? manager.getFullName() : null,
                user.isActive(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
