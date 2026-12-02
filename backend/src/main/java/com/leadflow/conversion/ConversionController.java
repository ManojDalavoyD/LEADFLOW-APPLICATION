package com.leadflow.conversion;

import com.leadflow.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lead-to-customer conversion endpoint restricted to {@code SALES_AGENT}.
 */
@RestController
public class ConversionController {

    private final ConversionService conversionService;

    public ConversionController(ConversionService conversionService) {
        this.conversionService = conversionService;
    }

    @PostMapping("/api/leads/{id}/convert")
    @PreAuthorize("hasRole('SALES_AGENT')")
    public ResponseEntity<ConversionResultDto> convertLead(
            @PathVariable("id") Long leadId,
            @Valid @RequestBody ConvertLeadRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(conversionService.convertLead(leadId, request.quoteId(), SecurityUtils.currentUser()));
    }
}
