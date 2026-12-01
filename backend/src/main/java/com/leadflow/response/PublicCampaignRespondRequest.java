package com.leadflow.response;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Public customer campaign response payload for {@code POST /api/public/campaigns/respond}.
 */
public record PublicCampaignRespondRequest(
        @NotBlank(message = "Token is required")
        String token,

        @NotBlank(message = "Full name is required")
        @Size(max = 150, message = "Full name must not exceed 150 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Valid email is required")
        @Size(max = 255)
        String email,

        @NotBlank(message = "Phone number is required")
        @Size(max = 30)
        String phone,

        @NotNull(message = "Age is required")
        @Min(value = 18, message = "Minimum age is 18")
        @Max(value = 100, message = "Maximum age is 100")
        Integer age,

        @NotNull(message = "Coverage amount is required")
        @DecimalMin(value = "0.01", message = "Coverage amount must be greater than zero")
        BigDecimal coverageAmount,

        @NotNull(message = "Explicit consent is required")
        Boolean consentGiven
) {
}
