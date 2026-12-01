package com.leadflow.lead;

/**
 * Outcome of processing a validated customer response into a lead.
 */
public record LeadCreationResult(
        Lead lead,
        boolean created
) {
}
