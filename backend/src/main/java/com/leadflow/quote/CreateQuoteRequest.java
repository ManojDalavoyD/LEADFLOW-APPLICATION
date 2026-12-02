package com.leadflow.quote;

import com.leadflow.product.ProductCode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Request payload to generate a quote for an assigned lead.
 */
public record CreateQuoteRequest(
        @Min(0) @Max(120) Integer customerAge,
        @NotNull @DecimalMin("0.01") BigDecimal coverageAmount,
        ProductCode productCode
) {
}
