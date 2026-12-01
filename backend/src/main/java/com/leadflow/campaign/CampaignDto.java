package com.leadflow.campaign;

import com.leadflow.product.ProductCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * External representation of a campaign record.
 */
public record CampaignDto(
        Long id,
        String campaignCode,
        String name,
        String description,
        ProductCode productCode,
        String productName,
        BigDecimal budget,
        LocalDate startDate,
        LocalDate endDate,
        CampaignStatus status,
        Long createdById,
        String createdByName,
        Long approvedById,
        String approvedByName,
        Instant approvedAt,
        String rejectionReason,
        Instant activatedAt,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static CampaignDto from(Campaign campaign) {
        return new CampaignDto(
                campaign.getId(),
                campaign.getCampaignCode(),
                campaign.getName(),
                campaign.getDescription(),
                campaign.getProduct().getProductCode(),
                campaign.getProduct().getProductName(),
                campaign.getBudget(),
                campaign.getStartDate(),
                campaign.getEndDate(),
                campaign.getStatus(),
                campaign.getCreatedBy().getId(),
                campaign.getCreatedBy().getFullName(),
                campaign.getApprovedBy() != null ? campaign.getApprovedBy().getId() : null,
                campaign.getApprovedBy() != null ? campaign.getApprovedBy().getFullName() : null,
                campaign.getApprovedAt(),
                campaign.getRejectionReason(),
                campaign.getActivatedAt(),
                campaign.getCompletedAt(),
                campaign.getCreatedAt(),
                campaign.getUpdatedAt()
        );
    }
}
