package com.leadflow.email;

/**
 * Campaign funnel event types mapped to {@code campaign_events.event_type}.
 */
public enum CampaignEventType {
    EMAIL_QUEUED,
    EMAIL_SENT,
    EMAIL_DELIVERED,
    EMAIL_BOUNCED,
    LINK_CLICKED,
    FORM_STARTED,
    FORM_SUBMITTED,
    UNSUBSCRIBED,
    LEAD_CREATED,
    QUOTE_GENERATED,
    CONVERTED
}
