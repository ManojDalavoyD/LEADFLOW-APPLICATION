package com.leadflow.campaign;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for campaign rejection or change-request decisions.
 */
public record CampaignDecisionRequest(
        @NotBlank(message = "Reason is required")
        @Size(max = 2000, message = "Reason must not exceed 2000 characters")
        String reason
) {
}
