package com.leadflow.response;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, rate-limited endpoint for processing dedicated unsubscribe action tokens.
 */
@RestController
@RequestMapping("/api/public")
public class PublicUnsubscribeController {

    private final PublicResponseService responseService;
    private final PublicRateLimiter rateLimiter;

    public PublicUnsubscribeController(PublicResponseService responseService, PublicRateLimiter rateLimiter) {
        this.responseService = responseService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/unsubscribe")
    public ResponseEntity<PublicUnsubscribeResult> unsubscribe(
            @Valid @RequestBody PublicUnsubscribeRequest request,
            HttpServletRequest servletRequest
    ) {
        String forwarded = servletRequest.getHeader("X-Forwarded-For");
        String clientIp = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : servletRequest.getRemoteAddr();
        rateLimiter.checkLimit(clientIp);
        return ResponseEntity.ok(responseService.unsubscribe(request.token()));
    }
}
