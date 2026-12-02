package com.leadflow.response;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Unauthenticated, rate-limited public customer endpoints for resolving and submitting campaign responses.
 */
@RestController
@RequestMapping("/api/public/campaigns")
public class PublicResponseController {

    private final PublicResponseService responseService;
    private final PublicCatalogService catalogService;
    private final PublicRateLimiter rateLimiter;

    public PublicResponseController(
            PublicResponseService responseService,
            PublicCatalogService catalogService,
            PublicRateLimiter rateLimiter
    ) {
        this.responseService = responseService;
        this.catalogService = catalogService;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping
    public ResponseEntity<List<PublicActiveCampaignDto>> listActiveCampaigns(HttpServletRequest servletRequest) {
        rateLimiter.checkLimit(resolveClientIp(servletRequest));
        return ResponseEntity.ok(catalogService.listActiveCampaigns());
    }

    @PostMapping("/{campaignCode}/inquire")
    public ResponseEntity<PublicCampaignRespondResult> inquire(
            @PathVariable String campaignCode,
            @Valid @RequestBody PublicCampaignInquiryRequest request,
            HttpServletRequest servletRequest
    ) {
        rateLimiter.checkLimit(resolveClientIp(servletRequest));
        return ResponseEntity.ok(catalogService.submitPublicInquiry(campaignCode, request));
    }

    @GetMapping("/resolve")
    public ResponseEntity<PublicCampaignResolveDto> resolve(
            @RequestParam("token") String token,
            HttpServletRequest servletRequest
    ) {
        rateLimiter.checkLimit(resolveClientIp(servletRequest));
        return ResponseEntity.ok(responseService.resolve(token));
    }

    @PostMapping("/respond")
    public ResponseEntity<PublicCampaignRespondResult> respond(
            @Valid @RequestBody PublicCampaignRespondRequest request,
            HttpServletRequest servletRequest
    ) {
        rateLimiter.checkLimit(resolveClientIp(servletRequest));
        return ResponseEntity.ok(responseService.respond(request));
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
