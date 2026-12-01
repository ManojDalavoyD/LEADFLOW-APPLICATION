package com.leadflow.recipient;

/**
 * Lifecycle states for a {@code campaign_recipients} record.
 */
public enum RecipientStatus {
    PENDING,
    SENT,
    DELIVERED,
    BOUNCED,
    RESPONDED,
    UNSUBSCRIBED
}
