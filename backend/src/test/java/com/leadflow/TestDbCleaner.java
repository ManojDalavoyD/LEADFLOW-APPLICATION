package com.leadflow;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Shared test helper that clears all domain tables in child-to-parent foreign-key order
 * so integration tests remain isolated regardless of execution order.
 */
@Component
public class TestDbCleaner {

    private static final List<String> TABLES_IN_DELETE_ORDER = List.of(
            "audit_logs",
            "conversions",
            "customers",
            "underwriting_reviews",
            "quotes",
            "premium_rate_rules",
            "lead_activities",
            "campaign_responses",
            "leads",
            "campaign_events",
            "email_messages",
            "recipient_action_tokens",
            "campaign_recipients",
            "contact_imports",
            "contacts",
            "campaigns",
            "products",
            "system_settings",
            "users"
    );

    private final JdbcTemplate jdbcTemplate;

    public TestDbCleaner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void cleanAll() {
        for (String table : TABLES_IN_DELETE_ORDER) {
            jdbcTemplate.update("DELETE FROM " + table);
        }
    }
}
