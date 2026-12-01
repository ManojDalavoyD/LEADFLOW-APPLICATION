package com.leadflow.email;

import com.leadflow.security.LeadFlowUserDetails;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for distributing campaign emails and retrieving email funnel statistics.
 */
@RestController
@RequestMapping("/api/campaigns/{campaignId}")
public class CampaignEmailController {

    private final CampaignDistributionService distributionService;

    public CampaignEmailController(CampaignDistributionService distributionService) {
        this.distributionService = distributionService;
    }

    @PostMapping("/send")
    @PreAuthorize("hasRole('CAMPAIGN_MANAGER')")
    public ResponseEntity<EmailDistributionResult> sendCampaignEmails(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long campaignId
    ) {
        return ResponseEntity.ok(distributionService.sendCampaignEmails(actor, campaignId));
    }

    @GetMapping("/email-statistics")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER')")
    public ResponseEntity<CampaignEmailStatsDto> getEmailStatistics(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long campaignId
    ) {
        return ResponseEntity.ok(distributionService.getEmailStatistics(actor, campaignId));
    }
}
