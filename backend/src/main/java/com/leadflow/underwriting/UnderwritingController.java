package com.leadflow.underwriting;

import com.leadflow.security.SecurityUtils;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Underwriting queue and decision endpoints restricted to {@code UNDERWRITER}.
 */
@RestController
public class UnderwritingController {

    private final UnderwritingService underwritingService;

    public UnderwritingController(UnderwritingService underwritingService) {
        this.underwritingService = underwritingService;
    }

    @GetMapping("/api/underwriting/queue")
    @PreAuthorize("hasRole('UNDERWRITER')")
    public ResponseEntity<List<UnderwritingQueueItemDto>> getQueue() {
        return ResponseEntity.ok(underwritingService.getQueue(SecurityUtils.currentUser()));
    }

    @PostMapping("/api/quotes/{id}/underwriting-decision")
    @PreAuthorize("hasRole('UNDERWRITER')")
    public ResponseEntity<UnderwritingReviewDto> submitDecision(
            @PathVariable("id") Long quoteId,
            @Valid @RequestBody UnderwritingDecisionRequest request) {
        return ResponseEntity.ok(underwritingService.submitDecision(
                quoteId, request, SecurityUtils.currentUser()));
    }
}
