package com.leadflow.contact;

import com.leadflow.common.PageResponse;
import com.leadflow.contactimport.ContactImportService;
import com.leadflow.security.LeadFlowUserDetails;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for listing contacts imported into a campaign.
 */
@RestController
@RequestMapping("/api/campaigns/{campaignId}/contacts")
public class ContactController {

    private final ContactImportService contactImportService;

    public ContactController(ContactImportService contactImportService) {
        this.contactImportService = contactImportService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER')")
    public ResponseEntity<PageResponse<CampaignContactDto>> listCampaignContacts(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long campaignId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(contactImportService.listCampaignContacts(actor, campaignId, page, size));
    }
}
