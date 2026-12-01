package com.leadflow.email;

import com.leadflow.product.ProductCode;

/**
 * Input context for rendering a branded LeadFlow campaign HTML email.
 */
public record CampaignEmailTemplateRequest(
        ProductCode productCode,
        String campaignCode,
        String campaignName,
        String description,
        String recipientName,
        String responseToken,
        String unsubscribeToken
) {
}
