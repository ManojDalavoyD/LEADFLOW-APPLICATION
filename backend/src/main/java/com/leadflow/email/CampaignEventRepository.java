package com.leadflow.email;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Persistence access for {@link CampaignEvent} records.
 */
public interface CampaignEventRepository extends JpaRepository<CampaignEvent, Long> {

    long countByCampaignIdAndEventType(Long campaignId, CampaignEventType eventType);

    @Query("""
            select e from CampaignEvent e
            join fetch e.campaign c
            order by e.occurredAt desc, e.id desc
            """)
    List<CampaignEvent> findRecentWithCampaign(Pageable pageable);
}
