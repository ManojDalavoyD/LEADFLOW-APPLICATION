package com.leadflow.contact;

import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.RecipientStatus;
import java.time.Instant;

/**
 * Campaign-scoped contact and recipient projection returned by {@code GET /api/campaigns/{id}/contacts}.
 */
public record CampaignContactDto(
        Long recipientId,
        Long contactId,
        String fullName,
        String email,
        String phone,
        int age,
        String stateCode,
        String postalCode,
        RecipientStatus recipientStatus,
        Instant createdAt
) {
    public static CampaignContactDto from(CampaignRecipient recipient) {
        Contact contact = recipient.getContact();
        return new CampaignContactDto(
                recipient.getId(),
                contact.getId(),
                contact.getFullName(),
                contact.getNormalizedEmail(),
                contact.getNormalizedPhone(),
                contact.getAge(),
                contact.getStateCode(),
                contact.getPostalCode(),
                recipient.getStatus(),
                recipient.getCreatedAt()
        );
    }
}
