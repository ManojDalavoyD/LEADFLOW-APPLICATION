package com.leadflow.lead;

import java.time.Instant;

/**
 * Lead activity timeline item DTO.
 */
public record LeadActivityDto(
        Long id,
        String activityType,
        String description,
        Long createdById,
        String createdByName,
        Instant createdAt
) {
    public static LeadActivityDto from(LeadActivity activity) {
        return new LeadActivityDto(
                activity.getId(),
                activity.getActivityType(),
                activity.getDescription(),
                activity.getCreatedBy() != null ? activity.getCreatedBy().getId() : null,
                activity.getCreatedBy() != null ? activity.getCreatedBy().getFullName() : null,
                activity.getCreatedAt()
        );
    }
}
