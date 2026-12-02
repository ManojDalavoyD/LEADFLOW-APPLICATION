package com.leadflow.pricing;

import com.leadflow.product.ProductCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pricing engine computing {@code Premium = Base Premium * Age Factor * Coverage Factor}
 * using active database rules and product underwriting thresholds.
 */
@Service
public class PremiumCalculationService {

    private final PricingRuleService pricingRuleService;

    public PremiumCalculationService(PricingRuleService pricingRuleService) {
        this.pricingRuleService = pricingRuleService;
    }

    /**
     * Calculates premium breakdown and underwriting requirement for the given product, age, and coverage.
     */
    @Transactional(readOnly = true)
    public PremiumCalculationResult calculate(
            ProductCode productCode,
            int customerAge,
            BigDecimal coverageAmount,
            LocalDate asOfDate) {
        PremiumRateRule rule = pricingRuleService.resolveActiveRule(
                productCode, customerAge, coverageAmount, asOfDate);
        BigDecimal threshold = pricingRuleService.getApprovalThreshold(productCode);

        BigDecimal calculatedPremium = rule.getBasePremium()
                .multiply(rule.getAgeFactor())
                .multiply(rule.getCoverageFactor())
                .setScale(2, RoundingMode.HALF_UP);

        boolean requiresUnderwriting = calculatedPremium.compareTo(threshold) > 0;

        return new PremiumCalculationResult(
                productCode,
                customerAge,
                coverageAmount,
                rule.getBasePremium(),
                rule.getAgeFactor(),
                rule.getCoverageFactor(),
                calculatedPremium,
                rule.getVersion(),
                threshold,
                requiresUnderwriting);
    }
}
