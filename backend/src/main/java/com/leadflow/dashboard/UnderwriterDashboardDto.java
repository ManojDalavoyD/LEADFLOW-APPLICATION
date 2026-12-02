package com.leadflow.dashboard;

import com.leadflow.product.ProductCode;
import com.leadflow.underwriting.UnderwritingDecision;
import java.time.Instant;
import java.util.List;

/**
 * Underwriting queue counts and immutable review history for {@code UNDERWRITER}.
 */
public record UnderwriterDashboardDto(
        long pendingUnderwritingCount,
        long approvedQuotesCount,
        long rejectedQuotesCount,
        List<ReviewHistoryItem> reviewHistory
) {

    public record ReviewHistoryItem(
            Long id,
            Long quoteId,
            String quoteNumber,
            ProductCode productCode,
            String contactName,
            String underwriterName,
            UnderwritingDecision decision,
            String reason,
            Instant reviewedAt
    ) {
    }
}
