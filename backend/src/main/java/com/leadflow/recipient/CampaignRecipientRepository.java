package com.leadflow.recipient;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link CampaignRecipient} records.
 */
public interface CampaignRecipientRepository extends JpaRepository<CampaignRecipient, Long> {

    boolean existsByCampaignIdAndContactId(Long campaignId, Long contactId);
}
