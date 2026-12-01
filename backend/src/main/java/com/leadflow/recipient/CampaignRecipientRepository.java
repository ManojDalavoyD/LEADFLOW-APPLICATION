package com.leadflow.recipient;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link CampaignRecipient} records.
 */
public interface CampaignRecipientRepository extends JpaRepository<CampaignRecipient, Long> {

    boolean existsByCampaignIdAndContactId(Long campaignId, Long contactId);

    @EntityGraph(attributePaths = {"contact", "campaign", "campaign.product"})
    Optional<CampaignRecipient> findByTokenHash(String tokenHash);

    @EntityGraph(attributePaths = {"contact"})
    Page<CampaignRecipient> findByCampaignId(Long campaignId, Pageable pageable);

    @EntityGraph(attributePaths = {"contact"})
    List<CampaignRecipient> findByCampaignIdAndStatus(Long campaignId, RecipientStatus status);

    long countByCampaignId(Long campaignId);

    long countByCampaignIdAndStatus(Long campaignId, RecipientStatus status);
}
