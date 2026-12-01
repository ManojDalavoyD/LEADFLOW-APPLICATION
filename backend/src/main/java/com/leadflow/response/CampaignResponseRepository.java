package com.leadflow.response;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link CampaignResponse} records.
 */
public interface CampaignResponseRepository extends JpaRepository<CampaignResponse, Long> {

    boolean existsByRecipientId(Long recipientId);

    Optional<CampaignResponse> findByRecipientId(Long recipientId);
}
