package com.leadflow.response;

/**
 * Safe confirmation payload returned by {@code POST /api/public/campaigns/respond}.
 */
public record PublicCampaignRespondResult(
        String campaignCode,
        boolean alreadyResponded,
        String message
) {
}
