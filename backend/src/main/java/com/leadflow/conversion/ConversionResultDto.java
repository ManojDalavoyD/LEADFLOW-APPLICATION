package com.leadflow.conversion;

import java.time.Instant;

/**
 * Response payload returned when a lead is converted into a customer.
 */
public record ConversionResultDto(
        Long conversionId,
        Long leadId,
        Long quoteId,
        Long customerId,
        String customerNumber,
        String quoteNumber,
        Instant convertedAt
) {
}
