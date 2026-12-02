package com.leadflow.pricing;

import com.leadflow.product.ProductCode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload to create a new versioned pricing rule for a product.
 */
public record CreatePricingRuleRequest(
        @NotNull ProductCode productCode,
        @Min(0) int ageMin,
        @Min(0) int ageMax,
        @NotNull @DecimalMin("0.01") BigDecimal coverageMin,
        @NotNull @DecimalMin("0.01") BigDecimal coverageMax,
        @NotNull @DecimalMin("0.01") BigDecimal basePremium,
        @NotNull @DecimalMin("0.0001") BigDecimal ageFactor,
        @NotNull @DecimalMin("0.0001") BigDecimal coverageFactor,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo
) {
}
