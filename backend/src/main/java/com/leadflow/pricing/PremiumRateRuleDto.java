package com.leadflow.pricing;

import com.leadflow.product.ProductCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Read projection for a {@link PremiumRateRule}.
 */
public record PremiumRateRuleDto(
        Long id,
        ProductCode productCode,
        String productName,
        int ageMin,
        int ageMax,
        BigDecimal coverageMin,
        BigDecimal coverageMax,
        BigDecimal basePremium,
        BigDecimal ageFactor,
        BigDecimal coverageFactor,
        int version,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        boolean active
) {

    public static PremiumRateRuleDto from(PremiumRateRule rule) {
        return new PremiumRateRuleDto(
                rule.getId(),
                rule.getProduct().getProductCode(),
                rule.getProduct().getProductName(),
                rule.getAgeMin(),
                rule.getAgeMax(),
                rule.getCoverageMin(),
                rule.getCoverageMax(),
                rule.getBasePremium(),
                rule.getAgeFactor(),
                rule.getCoverageFactor(),
                rule.getVersion(),
                rule.getEffectiveFrom(),
                rule.getEffectiveTo(),
                rule.isActive()
        );
    }
}
