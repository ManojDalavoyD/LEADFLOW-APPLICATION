package com.leadflow.conversion;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link Conversion} records.
 */
public interface ConversionRepository extends JpaRepository<Conversion, Long> {

    boolean existsByLeadId(Long leadId);

    boolean existsByQuoteId(Long quoteId);

    long countByLeadCampaignId(Long campaignId);
}
