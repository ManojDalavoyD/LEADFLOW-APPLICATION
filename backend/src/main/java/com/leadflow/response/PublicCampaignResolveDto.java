package com.leadflow.response;

import com.leadflow.product.ProductCode;

/**
 * Safe public projection returned by {@code GET /api/public/campaigns/resolve}.
 */
public record PublicCampaignResolveDto(
        String campaignCode,
        String campaignName,
        ProductCode productCode,
        String productName,
        String description,
        String prefillName,
        String prefillEmail,
        boolean alreadyResponded,
        String message
) {
}
