package com.leadflow.contactimport;

import com.leadflow.security.LeadFlowUserDetails;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * REST endpoints for uploading campaign contact CSV files.
 */
@RestController
@RequestMapping("/api/campaigns/{campaignId}/imports")
public class ContactImportController {

    private final ContactImportService contactImportService;

    public ContactImportController(ContactImportService contactImportService) {
        this.contactImportService = contactImportService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER')")
    public ResponseEntity<List<ContactImportDto>> listImports(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long campaignId
    ) {
        return ResponseEntity.ok(contactImportService.listCampaignImports(actor, campaignId));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CAMPAIGN_MANAGER')")
    public ResponseEntity<ContactImportDto> uploadCsv(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long campaignId,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(contactImportService.uploadCsv(actor, campaignId, file));
    }
}
