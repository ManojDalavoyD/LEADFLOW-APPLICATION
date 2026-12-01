package com.leadflow.email;

/**
 * Provider response metadata returned after dispatching a campaign email.
 */
public record EmailDispatchResult(
        String provider,
        String providerMessageId
) {
}
