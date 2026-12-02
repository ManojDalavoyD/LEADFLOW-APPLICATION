package com.leadflow.email;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence access for {@link CampaignEvent} records.
 */
public interface CampaignEventRepository extends JpaRepository<CampaignEvent, Long> {

    long countByCampaignIdAndEventType(Long campaignId, CampaignEventType eventType);

    long countByEventType(CampaignEventType eventType);

    @Query("""
            select count(distinct e.recipient.id) from CampaignEvent e
            where e.eventType = :eventType and e.recipient is not null
            """)
    long countDistinctRecipientByEventType(@Param("eventType") CampaignEventType eventType);

    @Query("""
            select count(distinct e.recipient.id) from CampaignEvent e
            where e.campaign.id = :campaignId
              and e.eventType = :eventType
              and e.recipient is not null
            """)
    long countDistinctRecipientByCampaignIdAndEventType(
            @Param("campaignId") Long campaignId,
            @Param("eventType") CampaignEventType eventType);

    @Query("""
            select e from CampaignEvent e
            join fetch e.campaign c
            order by e.occurredAt desc, e.id desc
            """)
    List<CampaignEvent> findRecentWithCampaign(Pageable pageable);
}
