package com.leadflow.audit;

import com.leadflow.common.PageResponse;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Paginated, filterable, and PII-redacted query service for {@link AuditLog} records.
 */
@Service
public class AuditQueryService {

    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password",
            "passwordhash",
            "token",
            "tokenhash",
            "secret",
            "email",
            "phone",
            "normalizedemail",
            "normalizedphone"
    );

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditQueryService(AuditLogRepository auditLogRepository, UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogDto> search(
            String entityType,
            String action,
            Long actorUserId,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size) {
        String normalizedEntity = blankToNull(entityType);
        String normalizedAction = blankToNull(action);
        Instant fromInstant = fromDate != null ? fromDate.atStartOfDay(ZoneOffset.UTC).toInstant() : null;
        Instant toInstant = toDate != null
                ? toDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).minusNanos(1).toInstant()
                : null;

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(size, 1), 100);

        Page<AuditLog> result = auditLogRepository.searchAuditLogs(
                normalizedEntity,
                normalizedAction,
                actorUserId,
                fromInstant,
                toInstant,
                PageRequest.of(safePage, safeSize));

        Set<Long> actorIds = result.getContent().stream()
                .map(AuditLog::getActorUserId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());

        Map<Long, String> actorNames = actorIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(actorIds).stream()
                        .collect(Collectors.toMap(User::getId, User::getFullName));

        List<AuditLogDto> items = result.getContent().stream()
                .map(log -> new AuditLogDto(
                        log.getId(),
                        log.getActorUserId(),
                        log.getActorUserId() != null ? actorNames.get(log.getActorUserId()) : "System",
                        log.getEntityType(),
                        log.getEntityId(),
                        log.getAction(),
                        sanitizeMap(log.getOldValues()),
                        sanitizeMap(log.getNewValues()),
                        log.getCreatedAt()))
                .toList();

        return new PageResponse<>(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    static Map<String, Object> sanitizeMap(Map<String, Object> source) {
        if (source == null) {
            return null;
        }
        Map<String, Object> sanitized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            String key = entry.getKey();
            if (isSensitiveKey(key)) {
                sanitized.put(key, "[REDACTED]");
            } else if (entry.getValue() instanceof Map<?, ?> nested) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) nested;
                sanitized.put(key, sanitizeMap(nestedMap));
            } else {
                sanitized.put(key, entry.getValue());
            }
        }
        return sanitized;
    }

    private static boolean isSensitiveKey(String key) {
        if (key == null) {
            return false;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        return SENSITIVE_KEYS.contains(lower)
                || lower.contains("password")
                || lower.contains("secret")
                || lower.contains("token");
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
