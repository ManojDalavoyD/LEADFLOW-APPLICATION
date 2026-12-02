package com.leadflow.analytics;

import com.leadflow.product.ProductCode;
import com.leadflow.security.LeadFlowUserDetails;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Role-scoped analytics endpoints backed by persisted database aggregations.
 */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RoleAnalyticsDto> adminAnalytics(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) ProductCode productCode,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Long assignedAgentId
    ) {
        return ResponseEntity.ok(analyticsService.getAdminAnalytics(
                actor, new AnalyticsFilter(fromDate, toDate, productCode, campaignId, assignedAgentId)));
    }

    @GetMapping("/marketing-manager")
    @PreAuthorize("hasRole('MARKETING_MANAGER')")
    public ResponseEntity<RoleAnalyticsDto> marketingManagerAnalytics(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) ProductCode productCode,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Long assignedAgentId
    ) {
        return ResponseEntity.ok(analyticsService.getMarketingManagerAnalytics(
                actor, new AnalyticsFilter(fromDate, toDate, productCode, campaignId, assignedAgentId)));
    }

    @GetMapping("/campaign-manager")
    @PreAuthorize("hasRole('CAMPAIGN_MANAGER')")
    public ResponseEntity<RoleAnalyticsDto> campaignManagerAnalytics(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) ProductCode productCode,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Long assignedAgentId
    ) {
        return ResponseEntity.ok(analyticsService.getCampaignManagerAnalytics(
                actor, new AnalyticsFilter(fromDate, toDate, productCode, campaignId, assignedAgentId)));
    }

    @GetMapping("/sales-agent")
    @PreAuthorize("hasRole('SALES_AGENT')")
    public ResponseEntity<RoleAnalyticsDto> salesAgentAnalytics(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) ProductCode productCode,
            @RequestParam(required = false) Long campaignId
    ) {
        return ResponseEntity.ok(analyticsService.getSalesAgentAnalytics(
                actor, new AnalyticsFilter(fromDate, toDate, productCode, campaignId, null)));
    }

    @GetMapping("/underwriter")
    @PreAuthorize("hasRole('UNDERWRITER')")
    public ResponseEntity<RoleAnalyticsDto> underwriterAnalytics(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) ProductCode productCode,
            @RequestParam(required = false) Long campaignId
    ) {
        return ResponseEntity.ok(analyticsService.getUnderwriterAnalytics(
                actor, new AnalyticsFilter(fromDate, toDate, productCode, campaignId, null)));
    }
}
