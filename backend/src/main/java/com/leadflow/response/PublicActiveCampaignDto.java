package com.leadflow.response;

import com.leadflow.product.ProductCode;
import java.time.LocalDate;

/**
 * Safe public projection of an {@code ACTIVE} insurance campaign for the marketing home page.
 */
public record PublicActiveCampaignDto(
        String campaignCode,
        String name,
        ProductCode productCode,
        String productName,
        String description,
        LocalDate startDate,
        LocalDate endDate
) {
}
