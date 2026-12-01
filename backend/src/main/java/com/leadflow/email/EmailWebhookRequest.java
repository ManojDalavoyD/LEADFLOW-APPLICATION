package com.leadflow.email;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/**
 * Inbound provider webhook payload for delivery and bounce notifications.
 */
public record EmailWebhookRequest(
        @NotBlank(message = "Provider message ID is required")
        String providerMessageId,

        @NotNull(message = "Event type is required")
        EmailWebhookEventType eventType,

        String reason,
        Instant occurredAt
) {
}
