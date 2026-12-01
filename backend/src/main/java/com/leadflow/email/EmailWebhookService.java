package com.leadflow.email;

import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Validates provider webhook authenticity and idempotently processes delivery/bounce events.
 */
@Service
public class EmailWebhookService {

    private final EmailMessageRepository emailMessageRepository;
    private final CampaignRecipientRepository recipientRepository;
    private final CampaignEventRepository campaignEventRepository;
    private final EmailProperties emailProperties;

    public EmailWebhookService(
            EmailMessageRepository emailMessageRepository,
            CampaignRecipientRepository recipientRepository,
            CampaignEventRepository campaignEventRepository,
            EmailProperties emailProperties
    ) {
        this.emailMessageRepository = emailMessageRepository;
        this.recipientRepository = recipientRepository;
        this.campaignEventRepository = campaignEventRepository;
        this.emailProperties = emailProperties;
    }

    @Transactional
    public Map<String, Object> processWebhook(String providedSecret, EmailWebhookRequest request) {
        verifyWebhookSecret(providedSecret);

        EmailMessage message = emailMessageRepository.findByProviderMessageId(request.providerMessageId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Email message not found for providerMessageId"));

        Instant eventTime = request.occurredAt() != null ? request.occurredAt() : Instant.now();

        if (request.eventType() == EmailWebhookEventType.DELIVERED) {
            if (message.getStatus() == EmailMessageStatus.DELIVERED || message.getStatus() == EmailMessageStatus.BOUNCED) {
                return Map.of("status", message.getStatus().name(), "idempotent", true);
            }
            message.setStatus(EmailMessageStatus.DELIVERED);
            message.setDeliveredAt(eventTime);
            emailMessageRepository.save(message);

            CampaignRecipient recipient = message.getRecipient();
            if (recipient.getStatus() == RecipientStatus.PENDING || recipient.getStatus() == RecipientStatus.SENT) {
                recipient.setStatus(RecipientStatus.DELIVERED);
                recipientRepository.save(recipient);
            }
            recordEvent(recipient, CampaignEventType.EMAIL_DELIVERED, message, eventTime);
            return Map.of("status", "DELIVERED", "idempotent", false);
        }

        // BOUNCED
        if (message.getStatus() == EmailMessageStatus.BOUNCED) {
            return Map.of("status", "BOUNCED", "idempotent", true);
        }
        message.setStatus(EmailMessageStatus.BOUNCED);
        message.setBouncedAt(eventTime);
        if (request.reason() != null && !request.reason().isBlank()) {
            message.setErrorMessage(request.reason().trim());
        }
        emailMessageRepository.save(message);

        CampaignRecipient recipient = message.getRecipient();
        if (recipient.getStatus() != RecipientStatus.RESPONDED && recipient.getStatus() != RecipientStatus.UNSUBSCRIBED) {
            recipient.setStatus(RecipientStatus.BOUNCED);
            recipientRepository.save(recipient);
        }
        recordEvent(recipient, CampaignEventType.EMAIL_BOUNCED, message, eventTime);
        return Map.of("status", "BOUNCED", "idempotent", false);
    }

    private void verifyWebhookSecret(String providedSecret) {
        String expected = emailProperties.getWebhookSecret();
        if (providedSecret == null || expected == null || expected.isBlank()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_WEBHOOK_SECRET", "Invalid webhook signature");
        }
        boolean matches = MessageDigest.isEqual(
                providedSecret.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8)
        );
        if (!matches) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_WEBHOOK_SECRET", "Invalid webhook signature");
        }
    }

    private void recordEvent(
            CampaignRecipient recipient,
            CampaignEventType eventType,
            EmailMessage message,
            Instant occurredAt
    ) {
        CampaignEvent event = new CampaignEvent();
        event.setCampaign(recipient.getCampaign());
        event.setRecipient(recipient);
        event.setEventType(eventType);
        event.setEventSource(message.getProvider().name());
        event.setEventReference(message.getProviderMessageId());
        event.setOccurredAt(occurredAt);
        campaignEventRepository.save(event);
    }
}
