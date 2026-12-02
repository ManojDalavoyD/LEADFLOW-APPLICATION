package com.leadflow.lead;

import com.leadflow.product.ProductCode;
import java.time.Instant;

/**
 * Summary lead DTO returned by {@code GET /api/leads}.
 */
public record LeadDto(
        Long id,
        LeadStatus status,
        String source,
        String lostReason,
        Instant createdAt,
        Instant updatedAt,
        Instant convertedAt,
        Long contactId,
        String contactName,
        String contactEmail,
        String contactPhone,
        int contactAge,
        String contactStateCode,
        String contactPostalCode,
        Long campaignId,
        String campaignCode,
        String campaignName,
        Long campaignManagerId,
        String campaignManagerName,
        String campaignManagerEmail,
        Long productId,
        ProductCode productCode,
        String productName,
        Long assignedAgentId,
        String assignedAgentName,
        String assignedAgentEmail
) {
    public static LeadDto from(Lead lead) {
        return new LeadDto(
                lead.getId(),
                lead.getStatus(),
                lead.getSource(),
                lead.getLostReason(),
                lead.getCreatedAt(),
                lead.getUpdatedAt(),
                lead.getConvertedAt(),
                lead.getContact().getId(),
                lead.getContact().getFullName(),
                lead.getContact().getEmail(),
                lead.getContact().getPhone(),
                lead.getContact().getAge(),
                lead.getContact().getStateCode(),
                lead.getContact().getPostalCode(),
                lead.getCampaign() != null ? lead.getCampaign().getId() : null,
                lead.getCampaign() != null ? lead.getCampaign().getCampaignCode() : null,
                lead.getCampaign() != null ? lead.getCampaign().getName() : null,
                lead.getCampaign() != null && lead.getCampaign().getCreatedBy() != null
                        ? lead.getCampaign().getCreatedBy().getId()
                        : null,
                lead.getCampaign() != null && lead.getCampaign().getCreatedBy() != null
                        ? lead.getCampaign().getCreatedBy().getFullName()
                        : null,
                lead.getCampaign() != null && lead.getCampaign().getCreatedBy() != null
                        ? lead.getCampaign().getCreatedBy().getEmail()
                        : null,
                lead.getProduct().getId(),
                lead.getProduct().getProductCode(),
                lead.getProduct().getProductName(),
                lead.getAssignedAgent() != null ? lead.getAssignedAgent().getId() : null,
                lead.getAssignedAgent() != null ? lead.getAssignedAgent().getFullName() : null,
                lead.getAssignedAgent() != null ? lead.getAssignedAgent().getEmail() : null
        );
    }
}
