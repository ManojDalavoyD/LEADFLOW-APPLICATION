package com.leadflow.dashboard;

import com.leadflow.campaign.CampaignStatus;
import com.leadflow.product.ProductCode;
import java.util.List;

/**
 * Campaign Manager dashboard metrics scoped strictly to campaigns created by the current user.
 */
public record CampaignManagerDashboardDto(
        long totalCampaigns,
        long csvAcceptedCount,
        long csvRejectedCount,
        long csvDuplicateCount,
        long emailsSent,
        long emailsDelivered,
        long emailsBounced,
        long uniqueClicks,
        long validResponses,
        long totalLeads,
        long totalQuotes,
        long totalConversions,
        List<CampaignSummaryItem> campaigns,
        List<MarketingManagerDashboardDto.AgentPerformanceItem> agentPerformance
) {

    public record CampaignSummaryItem(
            Long id,
            String campaignCode,
            String name,
            ProductCode productCode,
            CampaignStatus status,
            long csvAccepted,
            long csvRejected,
            long csvDuplicate,
            long emailsSent,
            long emailsDelivered,
            long emailsBounced,
            long uniqueClicks,
            long validResponses,
            long leads,
            long quotes,
            long conversions
    ) {
    }
}
