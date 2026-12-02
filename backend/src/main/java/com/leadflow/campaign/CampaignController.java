package com.leadflow.campaign;

import com.leadflow.common.PageResponse;
import com.leadflow.product.ProductCode;
import com.leadflow.security.LeadFlowUserDetails;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

/**
 * REST endpoints for campaign creation, listing, detail retrieval, and editable-state updates.
 */
@RestController
@RequestMapping("/api/campaigns")
public class CampaignController {

    private final CampaignService campaignService;
    private final CampaignRelationshipService campaignRelationshipService;

    public CampaignController(
            CampaignService campaignService,
            CampaignRelationshipService campaignRelationshipService
    ) {
        this.campaignService = campaignService;
        this.campaignRelationshipService = campaignRelationshipService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER')")
    public ResponseEntity<PageResponse<CampaignDto>> listCampaigns(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @RequestParam(required = false) CampaignStatus status,
            @RequestParam(required = false) ProductCode productCode,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(campaignService.listCampaigns(actor, status, productCode, search, page, size));
    }

    @PostMapping
    @PreAuthorize("hasRole('CAMPAIGN_MANAGER')")
    public ResponseEntity<CampaignDto> createCampaign(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @Valid @RequestBody CampaignRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(campaignService.createCampaign(actor, request));
    }

    @GetMapping("/assigned")
    @PreAuthorize("hasRole('SALES_AGENT')")
    public ResponseEntity<List<AssignedCampaignDto>> getAssignedCampaigns(
            @AuthenticationPrincipal LeadFlowUserDetails actor
    ) {
        return ResponseEntity.ok(campaignRelationshipService.getAssignedCampaignsForAgent(actor));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER')")
    public ResponseEntity<CampaignDto> getCampaign(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(campaignService.getCampaign(actor, id));
    }

    @GetMapping("/{id}/relationships")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER', 'SALES_AGENT')")
    public ResponseEntity<CampaignRelationshipsDto> getCampaignRelationships(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(campaignRelationshipService.getCampaignRelationships(actor, id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CAMPAIGN_MANAGER')")
    public ResponseEntity<CampaignDto> updateCampaign(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id,
            @Valid @RequestBody CampaignRequest request
    ) {
        return ResponseEntity.ok(campaignService.updateCampaign(actor, id, request));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasRole('CAMPAIGN_MANAGER')")
    public ResponseEntity<CampaignDto> submitCampaign(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(campaignService.submitCampaign(actor, id));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('MARKETING_MANAGER')")
    public ResponseEntity<CampaignDto> approveCampaign(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(campaignService.approveCampaign(actor, id));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('MARKETING_MANAGER')")
    public ResponseEntity<CampaignDto> rejectCampaign(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id,
            @Valid @RequestBody CampaignDecisionRequest request
    ) {
        return ResponseEntity.ok(campaignService.rejectCampaign(actor, id, request.reason()));
    }

    @PostMapping("/{id}/request-changes")
    @PreAuthorize("hasRole('MARKETING_MANAGER')")
    public ResponseEntity<CampaignDto> requestChanges(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id,
            @Valid @RequestBody CampaignDecisionRequest request
    ) {
        return ResponseEntity.ok(campaignService.requestChanges(actor, id, request.reason()));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAnyRole('CAMPAIGN_MANAGER', 'MARKETING_MANAGER')")
    public ResponseEntity<CampaignDto> activateCampaign(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(campaignService.activateCampaign(actor, id));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('CAMPAIGN_MANAGER', 'MARKETING_MANAGER')")
    public ResponseEntity<CampaignDto> cancelCampaign(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(campaignService.cancelCampaign(actor, id));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('CAMPAIGN_MANAGER', 'MARKETING_MANAGER')")
    public ResponseEntity<CampaignDto> completeCampaign(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(campaignService.completeCampaign(actor, id));
    }
}
