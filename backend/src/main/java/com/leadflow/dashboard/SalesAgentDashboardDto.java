package com.leadflow.dashboard;

import java.time.Instant;
import java.util.List;

/**
 * Personal lead, quote, conversion, and follow-up metrics for an authenticated Sales Agent.
 */
public record SalesAgentDashboardDto(
        long assignedLeads,
        long newLeads,
        long contactedLeads,
        long quotedLeads,
        long quotesGenerated,
        long convertedLeads,
        long lostLeads,
        double conversionRate,
        List<FollowUpItem> recentFollowUps
) {

    public record FollowUpItem(
            Long id,
            Long leadId,
            String contactName,
            String activityType,
            String description,
            Instant createdAt
    ) {
    }
}
