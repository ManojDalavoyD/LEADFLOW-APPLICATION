package com.leadflow.lead;

import com.leadflow.common.PageResponse;
import com.leadflow.product.ProductCode;
import com.leadflow.security.LeadFlowUserDetails;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Role-scoped REST endpoints for listing and inspecting leads.
 */
@RestController
@RequestMapping("/api/leads")
public class LeadController {

    private final LeadService leadService;

    public LeadController(LeadService leadService) {
        this.leadService = leadService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER', 'SALES_AGENT')")
    public ResponseEntity<PageResponse<LeadDto>> listLeads(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @RequestParam(required = false) LeadStatus status,
            @RequestParam(required = false) ProductCode productCode,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(defaultValue = "false") boolean unassignedOnly,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(leadService.listLeads(
                actor,
                status,
                productCode,
                campaignId,
                unassignedOnly,
                search,
                page,
                size
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER', 'SALES_AGENT')")
    public ResponseEntity<LeadDetailDto> getLead(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(leadService.getLead(actor, id));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('SALES_AGENT')")
    public ResponseEntity<LeadDetailDto> updateLeadStatus(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id,
            @Valid @RequestBody UpdateLeadStatusRequest request
    ) {
        return ResponseEntity.ok(leadService.updateLeadStatus(actor, id, request));
    }

    @PostMapping("/{id}/activities")
    @PreAuthorize("hasRole('SALES_AGENT')")
    public ResponseEntity<LeadActivityDto> addLeadActivity(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long id,
            @Valid @RequestBody CreateLeadActivityRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leadService.addLeadActivity(actor, id, request));
    }
}
