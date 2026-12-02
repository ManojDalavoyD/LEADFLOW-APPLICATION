package com.leadflow.campaign;

import com.leadflow.lead.LeadStatus;
import com.leadflow.product.ProductCode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Campaign summary for a Sales Agent showing the responsible Campaign Manager and the
 * agent's associated leads and converted customers for that campaign.
 */
public record AssignedCampaignDto(
        Long campaignId,
        String campaignCode,
        String campaignName,
        ProductCode productCode,
        String productName,
        CampaignStatus status,
        LocalDate startDate,
        LocalDate endDate,
        Long campaignManagerId,
        String campaignManagerName,
        String campaignManagerEmail,
        long leadCount,
        long convertedCount,
        List<AssignedCampaignCustomerItem> leadsAndCustomers
) {

    public record AssignedCampaignCustomerItem(
            Long leadId,
            LeadStatus leadStatus,
            String customerNumber,
            String fullName,
            String email,
            String phone,
            Instant createdAt,
            Instant convertedAt
    ) {
    }
}
