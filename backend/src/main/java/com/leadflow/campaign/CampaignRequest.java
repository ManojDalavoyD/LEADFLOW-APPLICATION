package com.leadflow.campaign;

import com.leadflow.product.ProductCode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload for creating or updating a campaign.
 */
public record CampaignRequest(
        @NotBlank(message = "Campaign name is required")
        @Size(max = 200, message = "Campaign name must not exceed 200 characters")
        String name,

        @Size(max = 4000, message = "Description is too long")
        String description,

        @NotNull(message = "Product code is required")
        ProductCode productCode,

        @NotNull(message = "Budget is required")
        @DecimalMin(value = "0.01", message = "Budget must be greater than zero")
        BigDecimal budget,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate
) {
}
