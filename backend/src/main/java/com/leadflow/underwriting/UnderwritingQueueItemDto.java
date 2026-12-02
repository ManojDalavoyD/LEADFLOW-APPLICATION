package com.leadflow.underwriting;

import com.leadflow.quote.QuoteDto;
import java.util.List;

/**
 * Underwriting queue item combining quote snapshot details, customer/agent context, and review history.
 */
public record UnderwritingQueueItemDto(
        QuoteDto quote,
        String contactName,
        String assignedAgentName,
        Long campaignId,
        String campaignCode,
        String campaignName,
        Long campaignManagerId,
        String campaignManagerName,
        String campaignManagerEmail,
        boolean exceedsThreshold,
        List<UnderwritingReviewDto> reviews
) {
}
