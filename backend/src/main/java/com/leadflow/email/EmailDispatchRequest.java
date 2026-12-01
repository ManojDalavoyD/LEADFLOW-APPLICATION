package com.leadflow.email;

/**
 * Outbound campaign email payload passed to {@link EmailService}.
 */
public record EmailDispatchRequest(
        String toEmail,
        String subject,
        String htmlBody
) {
}
