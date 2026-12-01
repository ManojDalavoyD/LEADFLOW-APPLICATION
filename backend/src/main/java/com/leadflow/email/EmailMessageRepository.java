package com.leadflow.email;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link EmailMessage} records.
 */
public interface EmailMessageRepository extends JpaRepository<EmailMessage, Long> {

    Optional<EmailMessage> findByProviderMessageId(String providerMessageId);

    long countByRecipientCampaignIdAndStatus(Long campaignId, EmailMessageStatus status);
}
