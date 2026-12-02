package com.leadflow.pricing;

import com.leadflow.product.ProductCode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload for calculating an insurance premium from active database pricing rules.
 */
public record PremiumCalculationRequest(
        @NotNull ProductCode productCode,
        @Min(0) int customerAge,
        @NotNull @DecimalMin("0.01") BigDecimal coverageAmount,
        LocalDate asOfDate
) {
}
