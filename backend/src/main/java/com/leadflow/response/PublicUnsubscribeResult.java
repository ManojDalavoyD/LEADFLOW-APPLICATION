package com.leadflow.response;

/**
 * Confirmation payload returned by {@code POST /api/public/unsubscribe}.
 */
public record PublicUnsubscribeResult(
        boolean unsubscribed,
        String message
) {
}
