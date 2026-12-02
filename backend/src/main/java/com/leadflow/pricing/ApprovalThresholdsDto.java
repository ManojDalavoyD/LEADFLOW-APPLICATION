package com.leadflow.pricing;

import com.leadflow.product.ProductCode;
import java.math.BigDecimal;
import java.util.Map;

/**
 * Product-level underwriting approval thresholds loaded from {@code system_settings}.
 */
public record ApprovalThresholdsDto(Map<ProductCode, BigDecimal> thresholds) {
}
