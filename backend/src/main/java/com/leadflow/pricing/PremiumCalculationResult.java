package com.leadflow.pricing;

import com.leadflow.product.ProductCode;
import java.math.BigDecimal;

/**
 * Transparent premium calculation breakdown and underwriting threshold evaluation.
 */
public record PremiumCalculationResult(
        ProductCode productCode,
        int customerAge,
        BigDecimal coverageAmount,
        BigDecimal basePremium,
        BigDecimal ageFactor,
        BigDecimal coverageFactor,
        BigDecimal calculatedPremium,
        int ruleVersion,
        BigDecimal threshold,
        boolean requiresUnderwriting
) {
}
