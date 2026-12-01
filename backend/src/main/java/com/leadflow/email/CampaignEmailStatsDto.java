package com.leadflow.email;

/**
 * Aggregated email distribution statistics returned by {@code GET /api/campaigns/{id}/email-statistics}.
 */
public record CampaignEmailStatsDto(
        Long campaignId,
        long totalRecipients,
        long pendingCount,
        long sentCount,
        long deliveredCount,
        long bouncedCount,
        long respondedCount,
        long unsubscribedCount,
        long failedMessagesCount
) {
}
