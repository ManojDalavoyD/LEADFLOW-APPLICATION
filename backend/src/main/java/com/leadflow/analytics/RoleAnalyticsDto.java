package com.leadflow.analytics;

import java.time.LocalDate;
import java.util.List;

/**
 * Role-scoped analytics response containing KPI cards with explicit numerator/denominator
 * definitions, funnel stages, status distributions, product breakdowns, and daily timelines.
 */
public record RoleAnalyticsDto(
        String role,
        String scopeDescription,
        LocalDate fromDate,
        LocalDate toDate,
        FilterOptions filterOptions,
        List<MetricCardDto> kpis,
        List<ChartPointDto> funnelStages,
        List<ChartPointDto> statusDistribution,
        List<BreakdownPointDto> productBreakdown,
        List<TimelinePointDto> timeline,
        String primaryTimelineLabel,
        String secondaryTimelineLabel
) {

    public record MetricCardDto(
            String key,
            String label,
            String formattedValue,
            long numerator,
            long denominator,
            String formula
    ) {
    }

    public record ChartPointDto(
            String label,
            long value,
            String hint
    ) {
    }

    public record BreakdownPointDto(
            String label,
            long total,
            long outcomeCount,
            double ratePercent
    ) {
    }

    public record TimelinePointDto(
            String date,
            long primaryCount,
            long secondaryCount
    ) {
    }

    public record FilterOption(
            Long id,
            String label
    ) {
    }

    public record FilterOptions(
            List<FilterOption> campaigns,
            List<FilterOption> agents,
            List<String> products
    ) {
    }
}
