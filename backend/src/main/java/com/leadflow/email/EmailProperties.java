package com.leadflow.email;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for {@link EmailService} providers.
 */
@ConfigurationProperties(prefix = "app.email")
public class EmailProperties {

    private String provider = "smtp";
    private String smtpProviderName = "MAILPIT";
    private String fromAddress = "no-reply@leadflow.local";
    private String fromName = "LeadFlow Insurance";
    private String webhookSecret = "leadflow-local-webhook-secret";

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getSmtpProviderName() {
        return smtpProviderName;
    }

    public void setSmtpProviderName(String smtpProviderName) {
        this.smtpProviderName = smtpProviderName;
    }

    public String getFromAddress() {
        return fromAddress;
    }

    public void setFromAddress(String fromAddress) {
        this.fromAddress = fromAddress;
    }

    public String getFromName() {
        return fromName;
    }

    public void setFromName(String fromName) {
        this.fromName = fromName;
    }

    public String getWebhookSecret() {
        return webhookSecret;
    }

    public void setWebhookSecret(String webhookSecret) {
        this.webhookSecret = webhookSecret;
    }
}
