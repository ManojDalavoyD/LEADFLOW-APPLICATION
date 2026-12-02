package com.leadflow.dashboard;

import com.leadflow.security.SecurityUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Role-scoped dashboard endpoints.
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminDashboardDto> adminDashboard() {
        return ResponseEntity.ok(dashboardService.getAdminDashboard());
    }

    @GetMapping("/marketing-manager")
    @PreAuthorize("hasRole('MARKETING_MANAGER')")
    public ResponseEntity<MarketingManagerDashboardDto> marketingManagerDashboard() {
        return ResponseEntity.ok(dashboardService.getMarketingManagerDashboard());
    }

    @GetMapping("/campaign-manager")
    @PreAuthorize("hasRole('CAMPAIGN_MANAGER')")
    public ResponseEntity<CampaignManagerDashboardDto> campaignManagerDashboard() {
        return ResponseEntity.ok(
                dashboardService.getCampaignManagerDashboard(SecurityUtils.currentUser().getId()));
    }

    @GetMapping("/sales-agent")
    @PreAuthorize("hasRole('SALES_AGENT')")
    public ResponseEntity<SalesAgentDashboardDto> salesAgentDashboard() {
        return ResponseEntity.ok(
                dashboardService.getSalesAgentDashboard(SecurityUtils.currentUser().getId()));
    }

    @GetMapping("/underwriter")
    @PreAuthorize("hasRole('UNDERWRITER')")
    public ResponseEntity<UnderwriterDashboardDto> underwriterDashboard() {
        return ResponseEntity.ok(dashboardService.getUnderwriterDashboard());
    }
}
