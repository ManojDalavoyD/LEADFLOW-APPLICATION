package com.leadflow.user;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload to activate or deactivate an employee account.
 */
public record UpdateUserStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
