package com.leadflow.campaign;

/**
 * Campaign lifecycle states defined in BUSINESS_RULES.md.
 */
public enum CampaignStatus {
    DRAFT,
    PENDING_APPROVAL,
    REQUESTED_CHANGES,
    APPROVED,
    REJECTED,
    ACTIVE,
    COMPLETED,
    CANCELLED;

    public boolean isEditable() {
        return this == DRAFT || this == REQUESTED_CHANGES;
    }
}
