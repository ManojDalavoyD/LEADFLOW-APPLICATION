package com.leadflow.email;

/**
 * Delivery lifecycle states for {@link EmailMessage}.
 */
public enum EmailMessageStatus {
    QUEUED,
    SENT,
    DELIVERED,
    BOUNCED,
    FAILED
}
