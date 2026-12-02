package com.leadflow.quote;

/**
 * Lifecycle status of an insurance quote mapped to {@code quotes.status}.
 */
public enum QuoteStatus {
    PENDING_UNDERWRITING,
    APPROVED,
    REJECTED,
    EXPIRED,
    ACCEPTED
}
