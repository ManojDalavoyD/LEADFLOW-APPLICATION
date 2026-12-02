package com.leadflow.common;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request to update the trusted public base URL used in customer-facing email links. */
public record PublicAppUrlRequest(
        @NotBlank @Size(max = 2048) String url
) {
}
