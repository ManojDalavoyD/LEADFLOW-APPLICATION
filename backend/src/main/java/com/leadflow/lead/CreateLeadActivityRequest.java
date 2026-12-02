package com.leadflow.lead;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for {@code POST /api/leads/{id}/activities}.
 */
public record CreateLeadActivityRequest(
        @NotBlank(message = "Activity type is required")
        @Size(max = 40, message = "Activity type must be at most 40 characters")
        String activityType,

        @NotBlank(message = "Description is required")
        @Size(max = 2000, message = "Description must be at most 2000 characters")
        String description
) {
}
