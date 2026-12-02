package com.leadflow.pricing;

import com.leadflow.product.ProductCode;
import com.leadflow.security.SecurityUtils;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for viewing and configuring database-driven pricing rules and approval thresholds.
 */
@RestController
@RequestMapping("/api/pricing")
public class PricingRuleController {

    private final PricingRuleService pricingRuleService;
    private final PremiumCalculationService premiumCalculationService;

    public PricingRuleController(
            PricingRuleService pricingRuleService,
            PremiumCalculationService premiumCalculationService) {
        this.pricingRuleService = pricingRuleService;
        this.premiumCalculationService = premiumCalculationService;
    }

    @GetMapping("/rules")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'SALES_AGENT', 'UNDERWRITER')")
    public ResponseEntity<List<PremiumRateRuleDto>> listActiveRules(
            @RequestParam(name = "productCode", required = false) ProductCode productCode) {
        return ResponseEntity.ok(pricingRuleService.listActiveRules(productCode));
    }

    @PostMapping("/rules")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PremiumRateRuleDto> createRule(@Valid @RequestBody CreatePricingRuleRequest request) {
        Long actorId = SecurityUtils.currentUser().getId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pricingRuleService.createRule(request, actorId));
    }

    @PatchMapping("/rules/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PremiumRateRuleDto> deactivateRule(@PathVariable("id") Long id) {
        Long actorId = SecurityUtils.currentUser().getId();
        return ResponseEntity.ok(pricingRuleService.deactivateRule(id, actorId));
    }

    @GetMapping("/thresholds")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'SALES_AGENT', 'UNDERWRITER')")
    public ResponseEntity<ApprovalThresholdsDto> getThresholds() {
        Map<ProductCode, java.math.BigDecimal> thresholds = pricingRuleService.getAllApprovalThresholds();
        return ResponseEntity.ok(new ApprovalThresholdsDto(thresholds));
    }

    @PutMapping("/thresholds")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApprovalThresholdsDto> updateThresholds(
            @Valid @RequestBody UpdateApprovalThresholdsRequest request) {
        Long actorId = SecurityUtils.currentUser().getId();
        return ResponseEntity.ok(new ApprovalThresholdsDto(
                pricingRuleService.updateApprovalThresholds(request.thresholds(), actorId)));
    }

    @PostMapping("/calculate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'SALES_AGENT', 'UNDERWRITER')")
    public ResponseEntity<PremiumCalculationResult> calculatePremium(
            @Valid @RequestBody PremiumCalculationRequest request) {
        return ResponseEntity.ok(premiumCalculationService.calculate(
                request.productCode(),
                request.customerAge(),
                request.coverageAmount(),
                request.asOfDate()));
    }
}
