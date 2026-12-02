package com.leadflow.analytics;

import com.leadflow.common.BusinessException;
import com.leadflow.product.ProductCode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Validated filter criteria for role-scoped analytics queries.
 */
public record AnalyticsFilter(
        LocalDate fromDate,
        LocalDate toDate,
        ProductCode productCode,
        Long campaignId,
        Long assignedAgentId
) {

    public AnalyticsFilter {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BusinessException("fromDate must not be after toDate");
        }
        if (toDate != null && toDate.equals(LocalDate.MAX)) {
            throw new BusinessException("toDate is outside the supported date range");
        }
        if (campaignId != null && campaignId <= 0) {
            throw new BusinessException("campaignId must be a positive value");
        }
        if (assignedAgentId != null && assignedAgentId <= 0) {
            throw new BusinessException("assignedAgentId must be a positive value");
        }
    }

    public Instant startInclusive() {
        return fromDate != null ? fromDate.atStartOfDay(ZoneOffset.UTC).toInstant() : null;
    }

    public Instant endExclusive() {
        return toDate != null ? toDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant() : null;
    }
}
