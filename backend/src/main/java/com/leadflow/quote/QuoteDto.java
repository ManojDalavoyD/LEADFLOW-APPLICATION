package com.leadflow.quote;

import com.leadflow.product.ProductCode;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Read projection for a {@link Quote} including immutable pricing snapshots.
 */
public record QuoteDto(
        Long id,
        String quoteNumber,
        Long leadId,
        ProductCode productCode,
        String productName,
        Long createdById,
        String createdByName,
        int customerAgeSnapshot,
        BigDecimal coverageAmount,
        BigDecimal basePremium,
        BigDecimal ageFactor,
        BigDecimal coverageFactor,
        BigDecimal calculatedPremium,
        BigDecimal thresholdSnapshot,
        int pricingRuleVersion,
        QuoteStatus status,
        Instant createdAt,
        Instant expiresAt,
        boolean expired
) {

    public static QuoteDto from(Quote quote) {
        boolean isExpired = quote.getStatus() == QuoteStatus.EXPIRED
                || (quote.getExpiresAt() != null && quote.getExpiresAt().isBefore(Instant.now()));
        return new QuoteDto(
                quote.getId(),
                quote.getQuoteNumber(),
                quote.getLead().getId(),
                quote.getProduct().getProductCode(),
                quote.getProduct().getProductName(),
                quote.getCreatedBy().getId(),
                quote.getCreatedBy().getFullName(),
                quote.getCustomerAgeSnapshot(),
                quote.getCoverageAmount(),
                quote.getBasePremium(),
                quote.getAgeFactor(),
                quote.getCoverageFactor(),
                quote.getCalculatedPremium(),
                quote.getThresholdSnapshot(),
                quote.getPricingRuleVersion(),
                quote.getStatus(),
                quote.getCreatedAt(),
                quote.getExpiresAt(),
                isExpired
        );
    }
}
