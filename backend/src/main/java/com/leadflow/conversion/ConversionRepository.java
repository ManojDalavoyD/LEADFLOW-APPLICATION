package com.leadflow.conversion;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link Conversion} records.
 */
public interface ConversionRepository extends JpaRepository<Conversion, Long> {

    boolean existsByLeadId(Long leadId);

    boolean existsByQuoteId(Long quoteId);

    long countByLeadCampaignId(Long campaignId);

    @EntityGraph(attributePaths = {"lead", "lead.contact", "lead.assignedAgent", "quote", "customer", "convertedBy"})
    List<Conversion> findAllWithDetailsByLeadCampaignIdOrderByConvertedAtDesc(Long campaignId);

    @EntityGraph(attributePaths = {"lead", "customer"})
    List<Conversion> findAllWithCustomerByLeadIdIn(List<Long> leadIds);
}
