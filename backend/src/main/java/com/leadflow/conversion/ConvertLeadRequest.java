package com.leadflow.conversion;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload for converting a lead using an approved, unexpired quote.
 */
public record ConvertLeadRequest(@NotNull Long quoteId) {
}
