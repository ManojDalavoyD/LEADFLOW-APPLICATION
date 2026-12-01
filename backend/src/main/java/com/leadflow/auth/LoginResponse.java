package com.leadflow.auth;

/**
 * Login response containing signed JWT, expiry in seconds, and user profile.
 */
public record LoginResponse(
        String token,
        long expiresIn,
        UserProfileDto user
) {
}
