package com.leadflow.audit;

import java.time.Instant;
import java.util.Map;

/**
 * Sanitized read projection for an immutable {@link AuditLog} entry.
 */
public record AuditLogDto(
        Long id,
        Long actorUserId,
        String actorName,
        String entityType,
        Long entityId,
        String action,
        Map<String, Object> oldValues,
        Map<String, Object> newValues,
        Instant createdAt
) {
}
