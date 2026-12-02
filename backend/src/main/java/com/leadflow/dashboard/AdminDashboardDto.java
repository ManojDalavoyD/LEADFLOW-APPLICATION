package com.leadflow.dashboard;

import java.time.Instant;
import java.util.List;

/**
 * Aggregated metrics and recent campaign activity for the Admin Dashboard.
 */
public record AdminDashboardDto(
        long totalUsers,
        long activeUsers,
        long totalCampaigns,
        long totalLeads,
        long totalQuotes,
        long totalConversions,
        List<CampaignActivityItem> recentCampaignActivity
) {

    public record CampaignActivityItem(
            Long id,
            Long campaignId,
            String campaignName,
            String eventType,
            String eventSource,
            String eventReference,
            Instant occurredAt
    ) {
    }
}
