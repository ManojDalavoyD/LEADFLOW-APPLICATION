package com.leadflow.underwriting;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload for submitting an underwriting decision on a pending quote.
 */
public record UnderwritingDecisionRequest(
        @NotNull UnderwritingDecision decision,
        String reason
) {
}
