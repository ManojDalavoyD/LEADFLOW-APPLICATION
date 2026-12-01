package com.leadflow.audit;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records structured business audit entries in {@code audit_logs}.
 * Callers must never pass passwords, JWTs, or raw security tokens in value maps.
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public AuditLog record(
            Long actorUserId,
            String entityType,
            Long entityId,
            String action,
            Map<String, Object> oldValues,
            Map<String, Object> newValues
    ) {
        AuditLog entry = new AuditLog();
        entry.setActorUserId(actorUserId);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setAction(action);
        entry.setOldValues(oldValues);
        entry.setNewValues(newValues);
        return auditLogRepository.save(entry);
    }
}
