package com.leadflow.product;

/**
 * Supported insurance product lines in LeadFlow.
 */
public enum ProductCode {
    HEALTH("HLT"),
    MOTOR("MTR"),
    LIFE("LIF");

    private final String campaignPrefix;

    ProductCode(String campaignPrefix) {
        this.campaignPrefix = campaignPrefix;
    }

    public String getCampaignPrefix() {
        return campaignPrefix;
    }
}
