package com.leadflow.audit;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link AuditLog} entries.
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
