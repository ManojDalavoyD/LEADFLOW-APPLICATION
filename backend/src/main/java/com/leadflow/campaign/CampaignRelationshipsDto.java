package com.leadflow.campaign;

import com.leadflow.lead.LeadStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Full relationship view for a campaign connecting its Campaign Manager, assigned Sales Agents,
 * associated leads, and converted customers.
 */
public record CampaignRelationshipsDto(
        CampaignDto campaign,
        CampaignUserSummary campaignManager,
        List<CampaignAgentSummary> assignedSalesAgents,
        List<CampaignLeadSummary> leads,
        List<CampaignCustomerSummary> customers
) {

    public record CampaignUserSummary(
            Long id,
            String fullName,
            String email
    ) {
    }

    public record CampaignAgentSummary(
            Long id,
            String fullName,
            String email,
            long leadCount,
            long convertedCount
    ) {
    }

    public record CampaignLeadSummary(
            Long leadId,
            LeadStatus status,
            String contactName,
            String contactEmail,
            String contactPhone,
            Long assignedAgentId,
            String assignedAgentName,
            String assignedAgentEmail,
            Instant createdAt,
            Instant convertedAt,
            String customerNumber
    ) {
    }

    public record CampaignCustomerSummary(
            Long customerId,
            String customerNumber,
            String fullName,
            String email,
            String phone,
            Long leadId,
            String quoteNumber,
            BigDecimal calculatedPremium,
            String assignedAgentName,
            Instant convertedAt,
            String convertedByName
    ) {
    }
}
