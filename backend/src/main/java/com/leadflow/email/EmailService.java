package com.leadflow.email;

/**
 * Provider-agnostic email dispatch abstraction (Mailpit SMTP locally, Amazon SES in production).
 */
public interface EmailService {

    EmailDispatchResult sendCampaignEmail(EmailDispatchRequest request);
}
