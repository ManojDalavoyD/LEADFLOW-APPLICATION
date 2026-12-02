package com.leadflow.pricing;

import com.leadflow.product.ProductCode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.Map;

/**
 * Request payload to update product underwriting approval thresholds.
 */
public record UpdateApprovalThresholdsRequest(
        @NotEmpty Map<@NotNull ProductCode, @NotNull @DecimalMin("0.01") BigDecimal> thresholds
) {
}
