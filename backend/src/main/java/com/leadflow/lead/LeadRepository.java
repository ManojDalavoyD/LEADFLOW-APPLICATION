package com.leadflow.lead;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link Lead} entities.
 */
public interface LeadRepository extends JpaRepository<Lead, Long> {

    Optional<Lead> findFirstByContactIdAndCampaignIdAndStatusNot(
            Long contactId,
            Long campaignId,
            LeadStatus excludedStatus
    );

    long countByContactIdAndCampaignId(Long contactId, Long campaignId);
}
