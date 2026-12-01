package com.leadflow.response;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for {@code POST /api/public/unsubscribe}.
 */
public record PublicUnsubscribeRequest(
        @NotBlank(message = "Unsubscribe token is required")
        String token
) {
}
