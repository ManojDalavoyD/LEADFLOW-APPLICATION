package com.leadflow.lead;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for {@code PATCH /api/leads/{id}/status}.
 */
public record UpdateLeadStatusRequest(
        @NotNull(message = "Status is required")
        LeadStatus status,

        @Size(max = 1000, message = "Lost reason must be at most 1000 characters")
        String lostReason
) {
}
