package com.leadflow.underwriting;

import java.time.Instant;

/**
 * Read projection for an {@link UnderwritingReview} history entry.
 */
public record UnderwritingReviewDto(
        Long id,
        Long quoteId,
        Long underwriterId,
        String underwriterName,
        UnderwritingDecision decision,
        String reason,
        Instant reviewedAt
) {

    public static UnderwritingReviewDto from(UnderwritingReview review) {
        return new UnderwritingReviewDto(
                review.getId(),
                review.getQuote().getId(),
                review.getUnderwriter().getId(),
                review.getUnderwriter().getFullName(),
                review.getDecision(),
                review.getDecisionReason(),
                review.getReviewedAt()
        );
    }
}
