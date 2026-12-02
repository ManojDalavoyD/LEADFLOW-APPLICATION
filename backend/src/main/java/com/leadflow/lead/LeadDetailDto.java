package com.leadflow.lead;

import com.leadflow.product.ProductCode;
import java.time.Instant;
import java.util.List;

/**
 * Detailed lead DTO returned by {@code GET /api/leads/{id}}, including activity timeline.
 */
public record LeadDetailDto(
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
        Long productId,
        ProductCode productCode,
        String productName,
        Long assignedAgentId,
        String assignedAgentName,
        String assignedAgentEmail,
        List<LeadActivityDto> activities
) {
    public static LeadDetailDto from(Lead lead, List<LeadActivity> activities) {
        LeadDto summary = LeadDto.from(lead);
        return new LeadDetailDto(
                summary.id(),
                summary.status(),
                summary.source(),
                summary.lostReason(),
                summary.createdAt(),
                summary.updatedAt(),
                summary.convertedAt(),
                summary.contactId(),
                summary.contactName(),
                summary.contactEmail(),
                summary.contactPhone(),
                summary.contactAge(),
                summary.contactStateCode(),
                summary.contactPostalCode(),
                summary.campaignId(),
                summary.campaignCode(),
                summary.campaignName(),
                summary.productId(),
                summary.productCode(),
                summary.productName(),
                summary.assignedAgentId(),
                summary.assignedAgentName(),
                summary.assignedAgentEmail(),
                activities.stream().map(LeadActivityDto::from).toList()
        );
    }
}
