package com.leadflow.common;

import com.leadflow.security.LeadFlowUserDetails;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only view and update endpoints for the public base URL used in generated email links. */
@RestController
@RequestMapping("/api/admin/settings/public-app-url")
@PreAuthorize("hasAuthority('SYSTEM_SETTINGS_MANAGE')")
public class PublicAppUrlController {

    private final PublicAppUrlService publicAppUrlService;

    public PublicAppUrlController(PublicAppUrlService publicAppUrlService) {
        this.publicAppUrlService = publicAppUrlService;
    }

    @GetMapping
    public ResponseEntity<PublicAppUrlResponse> getPublicAppUrl() {
        return ResponseEntity.ok(new PublicAppUrlResponse(publicAppUrlService.getPublicAppUrl()));
    }

    @PutMapping
    public ResponseEntity<PublicAppUrlResponse> updatePublicAppUrl(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @Valid @RequestBody PublicAppUrlRequest request
    ) {
        return ResponseEntity.ok(publicAppUrlService.updatePublicAppUrl(request.url(), actor.getId()));
    }
}
