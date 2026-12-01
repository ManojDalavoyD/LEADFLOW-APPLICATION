package com.leadflow.email;

/**
 * Summary returned after executing {@code POST /api/campaigns/{id}/send}.
 */
public record EmailDistributionResult(
        Long campaignId,
        int eligibleCount,
        int sentCount,
        int failedCount
) {
}
