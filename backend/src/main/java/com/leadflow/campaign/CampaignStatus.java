package com.leadflow.campaign;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Campaign lifecycle states and explicit transition guard table defined in BUSINESS_RULES.md.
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

    private static final Map<CampaignStatus, Set<CampaignStatus>> ALLOWED_TRANSITIONS =
            new EnumMap<>(CampaignStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(DRAFT, EnumSet.of(PENDING_APPROVAL));
        ALLOWED_TRANSITIONS.put(PENDING_APPROVAL, EnumSet.of(APPROVED, REJECTED, REQUESTED_CHANGES));
        ALLOWED_TRANSITIONS.put(REQUESTED_CHANGES, EnumSet.of(PENDING_APPROVAL));
        ALLOWED_TRANSITIONS.put(APPROVED, EnumSet.of(ACTIVE, CANCELLED));
        ALLOWED_TRANSITIONS.put(ACTIVE, EnumSet.of(COMPLETED, CANCELLED));
        ALLOWED_TRANSITIONS.put(REJECTED, EnumSet.noneOf(CampaignStatus.class));
        ALLOWED_TRANSITIONS.put(COMPLETED, EnumSet.noneOf(CampaignStatus.class));
        ALLOWED_TRANSITIONS.put(CANCELLED, EnumSet.noneOf(CampaignStatus.class));
    }

    public boolean isEditable() {
        return this == DRAFT || this == REQUESTED_CHANGES;
    }

    public boolean canTransitionTo(CampaignStatus target) {
        if (target == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(this, EnumSet.noneOf(CampaignStatus.class)).contains(target);
    }

    public Set<CampaignStatus> allowedNextStates() {
        return Set.copyOf(ALLOWED_TRANSITIONS.getOrDefault(this, EnumSet.noneOf(CampaignStatus.class)));
    }
}
