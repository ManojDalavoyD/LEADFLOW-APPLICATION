package com.leadflow.email;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link CampaignEvent} records.
 */
public interface CampaignEventRepository extends JpaRepository<CampaignEvent, Long> {

    long countByCampaignIdAndEventType(Long campaignId, CampaignEventType eventType);
}
