package com.leadflow.dashboard;

import java.util.List;

/**
 * Department-wide funnel metrics, rates, and agent performance for Marketing Manager.
 */
public record MarketingManagerDashboardDto(
        long totalCampaigns,
        long pendingApprovals,
        long contactsImported,
        long emailsSent,
        long emailsDelivered,
        long emailsBounced,
        long uniqueClicks,
        long validResponses,
        long totalLeads,
        long totalQuotes,
        long totalConversions,
        double deliveryRate,
        double bounceRate,
        double uniqueClickRate,
        double responseRate,
        double leadGenerationRate,
        double conversionRate,
        List<AgentPerformanceItem> agentPerformance
) {

    public record AgentPerformanceItem(
            Long agentId,
            String agentName,
            long assignedLeads,
            long convertedLeads,
            double conversionRate
    ) {
    }
}
