package com.leadflow.quote;

import com.leadflow.security.SecurityUtils;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Quote generation and retrieval endpoints for leads and underwriting.
 */
@RestController
public class QuoteController {

    private final QuoteService quoteService;

    public QuoteController(QuoteService quoteService) {
        this.quoteService = quoteService;
    }

    @PostMapping("/api/leads/{id}/quotes")
    @PreAuthorize("hasRole('SALES_AGENT')")
    public ResponseEntity<QuoteDto> generateQuote(
            @PathVariable("id") Long leadId,
            @Valid @RequestBody CreateQuoteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quoteService.generateQuote(leadId, request, SecurityUtils.currentUser()));
    }

    @GetMapping("/api/leads/{id}/quotes")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER', 'SALES_AGENT')")
    public ResponseEntity<List<QuoteDto>> listLeadQuotes(@PathVariable("id") Long leadId) {
        return ResponseEntity.ok(quoteService.listLeadQuotes(leadId, SecurityUtils.currentUser()));
    }

    @GetMapping("/api/quotes/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER', 'SALES_AGENT', 'UNDERWRITER')")
    public ResponseEntity<QuoteDto> getQuote(@PathVariable("id") Long quoteId) {
        return ResponseEntity.ok(quoteService.getQuote(quoteId, SecurityUtils.currentUser()));
    }
}
