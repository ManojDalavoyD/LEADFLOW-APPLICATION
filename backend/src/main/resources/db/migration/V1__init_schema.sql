-- LeadFlow V1 Initial MySQL 8 Schema (19 Core Tables)
-- Engine: InnoDB | Charset: utf8mb4_unicode_ci

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    phone VARCHAR(30) NULL,
    role VARCHAR(30) NOT NULL,
    manager_id BIGINT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT fk_users_manager FOREIGN KEY (manager_id) REFERENCES users (id),
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER', 'SALES_AGENT', 'UNDERWRITER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_users_role_active ON users (role, is_active);
CREATE INDEX idx_users_manager_id ON users (manager_id);

CREATE TABLE products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_code VARCHAR(30) NOT NULL,
    product_name VARCHAR(100) NOT NULL,
    description TEXT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_products PRIMARY KEY (id),
    CONSTRAINT uq_products_code UNIQUE (product_code),
    CONSTRAINT chk_products_code CHECK (product_code IN ('HEALTH', 'MOTOR', 'LIFE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE campaigns (
    id BIGINT NOT NULL AUTO_INCREMENT,
    campaign_code VARCHAR(50) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description TEXT NULL,
    product_id BIGINT NOT NULL,
    budget DECIMAL(15,2) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_by BIGINT NOT NULL,
    approved_by BIGINT NULL,
    approved_at TIMESTAMP NULL,
    rejection_reason TEXT NULL,
    activated_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_campaigns PRIMARY KEY (id),
    CONSTRAINT uq_campaigns_code UNIQUE (campaign_code),
    CONSTRAINT fk_campaigns_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_campaigns_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_campaigns_approved_by FOREIGN KEY (approved_by) REFERENCES users (id),
    CONSTRAINT chk_campaigns_budget CHECK (budget > 0),
    CONSTRAINT chk_campaigns_dates CHECK (end_date > start_date),
    CONSTRAINT chk_campaigns_status CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'REQUESTED_CHANGES', 'APPROVED', 'REJECTED', 'ACTIVE', 'COMPLETED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_campaigns_created_by_status ON campaigns (created_by, status);
CREATE INDEX idx_campaigns_status_dates ON campaigns (status, start_date, end_date);
CREATE INDEX idx_campaigns_product_id ON campaigns (product_id);

CREATE TABLE contacts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(255) NOT NULL,
    normalized_email VARCHAR(255) NOT NULL,
    phone VARCHAR(30) NOT NULL,
    normalized_phone VARCHAR(30) NOT NULL,
    age INT NOT NULL,
    state_code VARCHAR(20) NOT NULL,
    postal_code VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_contacts PRIMARY KEY (id),
    CONSTRAINT uq_contacts_normalized_email UNIQUE (normalized_email),
    CONSTRAINT uq_contacts_normalized_phone UNIQUE (normalized_phone),
    CONSTRAINT chk_contacts_age CHECK (age BETWEEN 18 AND 120)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE contact_imports (
    id BIGINT NOT NULL AUTO_INCREMENT,
    campaign_id BIGINT NOT NULL,
    uploaded_by BIGINT NOT NULL,
    original_file_name VARCHAR(255) NOT NULL,
    stored_file_key VARCHAR(500) NOT NULL,
    total_rows INT NOT NULL DEFAULT 0,
    accepted_count INT NOT NULL DEFAULT 0,
    rejected_count INT NOT NULL DEFAULT 0,
    duplicate_count INT NOT NULL DEFAULT 0,
    import_status VARCHAR(30) NOT NULL,
    validation_report JSON NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP NULL,
    CONSTRAINT pk_contact_imports PRIMARY KEY (id),
    CONSTRAINT fk_contact_imports_campaign FOREIGN KEY (campaign_id) REFERENCES campaigns (id),
    CONSTRAINT fk_contact_imports_uploaded_by FOREIGN KEY (uploaded_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_contact_imports_campaign_id ON contact_imports (campaign_id);

CREATE TABLE campaign_recipients (
    id BIGINT NOT NULL AUTO_INCREMENT,
    campaign_id BIGINT NOT NULL,
    contact_id BIGINT NOT NULL,
    token_hash VARCHAR(128) NOT NULL,
    status VARCHAR(30) NOT NULL,
    email_address_snapshot VARCHAR(255) NOT NULL,
    first_clicked_at TIMESTAMP NULL,
    responded_at TIMESTAMP NULL,
    token_expires_at TIMESTAMP NOT NULL,
    revoked_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_campaign_recipients PRIMARY KEY (id),
    CONSTRAINT uq_campaign_recipients_camp_contact UNIQUE (campaign_id, contact_id),
    CONSTRAINT uq_campaign_recipients_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_campaign_recipients_campaign FOREIGN KEY (campaign_id) REFERENCES campaigns (id),
    CONSTRAINT fk_campaign_recipients_contact FOREIGN KEY (contact_id) REFERENCES contacts (id),
    CONSTRAINT chk_campaign_recipients_status CHECK (status IN ('PENDING', 'SENT', 'DELIVERED', 'BOUNCED', 'RESPONDED', 'UNSUBSCRIBED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_campaign_recipients_campaign_status ON campaign_recipients (campaign_id, status);

CREATE TABLE email_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT NOT NULL,
    provider VARCHAR(30) NOT NULL,
    provider_message_id VARCHAR(255) NULL,
    recipient_email VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    status VARCHAR(30) NOT NULL,
    sent_at TIMESTAMP NULL,
    delivered_at TIMESTAMP NULL,
    bounced_at TIMESTAMP NULL,
    error_message TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_email_messages PRIMARY KEY (id),
    CONSTRAINT fk_email_messages_recipient FOREIGN KEY (recipient_id) REFERENCES campaign_recipients (id),
    CONSTRAINT chk_email_messages_provider CHECK (provider IN ('MAILPIT', 'SES')),
    CONSTRAINT chk_email_messages_status CHECK (status IN ('QUEUED', 'SENT', 'DELIVERED', 'BOUNCED', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_email_messages_recipient_id ON email_messages (recipient_id);
CREATE INDEX idx_email_messages_provider_msg_id ON email_messages (provider_message_id);
CREATE INDEX idx_email_messages_status ON email_messages (status);

CREATE TABLE campaign_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    campaign_id BIGINT NOT NULL,
    recipient_id BIGINT NULL,
    event_type VARCHAR(40) NOT NULL,
    event_source VARCHAR(50) NOT NULL,
    event_reference VARCHAR(255) NULL,
    metadata JSON NULL,
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_campaign_events PRIMARY KEY (id),
    CONSTRAINT fk_campaign_events_campaign FOREIGN KEY (campaign_id) REFERENCES campaigns (id),
    CONSTRAINT fk_campaign_events_recipient FOREIGN KEY (recipient_id) REFERENCES campaign_recipients (id),
    CONSTRAINT chk_campaign_events_type CHECK (event_type IN (
        'EMAIL_QUEUED', 'EMAIL_SENT', 'EMAIL_DELIVERED', 'EMAIL_BOUNCED',
        'LINK_CLICKED', 'FORM_STARTED', 'FORM_SUBMITTED', 'UNSUBSCRIBED',
        'LEAD_CREATED', 'QUOTE_GENERATED', 'CONVERTED'
    ))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_campaign_events_camp_type_time ON campaign_events (campaign_id, event_type, occurred_at);
CREATE INDEX idx_campaign_events_recipient_id ON campaign_events (recipient_id);
CREATE INDEX idx_campaign_events_ref ON campaign_events (event_reference);

CREATE TABLE leads (
    id BIGINT NOT NULL AUTO_INCREMENT,
    contact_id BIGINT NOT NULL,
    campaign_id BIGINT NULL,
    product_id BIGINT NOT NULL,
    assigned_agent_id BIGINT NULL,
    status VARCHAR(30) NOT NULL,
    source VARCHAR(50) NOT NULL,
    lost_reason TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    converted_at TIMESTAMP NULL,
    CONSTRAINT pk_leads PRIMARY KEY (id),
    CONSTRAINT fk_leads_contact FOREIGN KEY (contact_id) REFERENCES contacts (id),
    CONSTRAINT fk_leads_campaign FOREIGN KEY (campaign_id) REFERENCES campaigns (id),
    CONSTRAINT fk_leads_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_leads_assigned_agent FOREIGN KEY (assigned_agent_id) REFERENCES users (id),
    CONSTRAINT chk_leads_status CHECK (status IN ('NEW', 'CONTACTED', 'QUOTED', 'CONVERTED', 'LOST'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_leads_agent_status ON leads (assigned_agent_id, status);
CREATE INDEX idx_leads_campaign_id ON leads (campaign_id);
CREATE INDEX idx_leads_contact_campaign ON leads (contact_id, campaign_id);

CREATE TABLE campaign_responses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    campaign_id BIGINT NOT NULL,
    recipient_id BIGINT NOT NULL,
    contact_id BIGINT NOT NULL,
    lead_id BIGINT NULL,
    submitted_name VARCHAR(150) NOT NULL,
    submitted_email VARCHAR(255) NOT NULL,
    submitted_phone VARCHAR(30) NOT NULL,
    submitted_age INT NOT NULL,
    submitted_coverage DECIMAL(15,2) NOT NULL,
    consent_given BOOLEAN NOT NULL,
    consent_at TIMESTAMP NOT NULL,
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_campaign_responses PRIMARY KEY (id),
    CONSTRAINT fk_campaign_responses_campaign FOREIGN KEY (campaign_id) REFERENCES campaigns (id),
    CONSTRAINT fk_campaign_responses_recipient FOREIGN KEY (recipient_id) REFERENCES campaign_recipients (id),
    CONSTRAINT fk_campaign_responses_contact FOREIGN KEY (contact_id) REFERENCES contacts (id),
    CONSTRAINT fk_campaign_responses_lead FOREIGN KEY (lead_id) REFERENCES leads (id),
    CONSTRAINT chk_campaign_responses_consent CHECK (consent_given = TRUE)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_campaign_responses_campaign_id ON campaign_responses (campaign_id);
CREATE INDEX idx_campaign_responses_recipient_id ON campaign_responses (recipient_id);

CREATE TABLE lead_activities (
    id BIGINT NOT NULL AUTO_INCREMENT,
    lead_id BIGINT NOT NULL,
    activity_type VARCHAR(40) NOT NULL,
    description TEXT NOT NULL,
    created_by BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_lead_activities PRIMARY KEY (id),
    CONSTRAINT fk_lead_activities_lead FOREIGN KEY (lead_id) REFERENCES leads (id),
    CONSTRAINT fk_lead_activities_created_by FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_lead_activities_lead_created ON lead_activities (lead_id, created_at);

CREATE TABLE premium_rate_rules (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    age_min INT NOT NULL,
    age_max INT NOT NULL,
    coverage_min DECIMAL(15,2) NOT NULL,
    coverage_max DECIMAL(15,2) NOT NULL,
    base_premium DECIMAL(15,2) NOT NULL,
    age_factor DECIMAL(8,4) NOT NULL,
    coverage_factor DECIMAL(8,4) NOT NULL,
    version INT NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_premium_rate_rules PRIMARY KEY (id),
    CONSTRAINT fk_premium_rate_rules_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT chk_rate_rules_age CHECK (age_max >= age_min),
    CONSTRAINT chk_rate_rules_coverage CHECK (coverage_max >= coverage_min)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_rate_rules_lookup ON premium_rate_rules (product_id, is_active, effective_from, effective_to);

CREATE TABLE quotes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quote_number VARCHAR(50) NOT NULL,
    lead_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    created_by BIGINT NOT NULL,
    customer_age_snapshot INT NOT NULL,
    coverage_amount DECIMAL(15,2) NOT NULL,
    base_premium DECIMAL(15,2) NOT NULL,
    age_factor DECIMAL(8,4) NOT NULL,
    coverage_factor DECIMAL(8,4) NOT NULL,
    calculated_premium DECIMAL(15,2) NOT NULL,
    threshold_snapshot DECIMAL(15,2) NOT NULL,
    pricing_rule_version INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    CONSTRAINT pk_quotes PRIMARY KEY (id),
    CONSTRAINT uq_quotes_quote_number UNIQUE (quote_number),
    CONSTRAINT fk_quotes_lead FOREIGN KEY (lead_id) REFERENCES leads (id),
    CONSTRAINT fk_quotes_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_quotes_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT chk_quotes_status CHECK (status IN ('PENDING_UNDERWRITING', 'APPROVED', 'REJECTED', 'EXPIRED', 'ACCEPTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_quotes_lead_id ON quotes (lead_id);
CREATE INDEX idx_quotes_status_expires ON quotes (status, expires_at);

CREATE TABLE underwriting_reviews (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quote_id BIGINT NOT NULL,
    underwriter_id BIGINT NOT NULL,
    decision VARCHAR(30) NOT NULL,
    decision_reason TEXT NULL,
    reviewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_underwriting_reviews PRIMARY KEY (id),
    CONSTRAINT fk_underwriting_reviews_quote FOREIGN KEY (quote_id) REFERENCES quotes (id),
    CONSTRAINT fk_underwriting_reviews_underwriter FOREIGN KEY (underwriter_id) REFERENCES users (id),
    CONSTRAINT chk_underwriting_reviews_decision CHECK (decision IN ('APPROVED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_underwriting_reviews_quote ON underwriting_reviews (quote_id);
CREATE INDEX idx_underwriting_reviews_underwriter ON underwriting_reviews (underwriter_id);

CREATE TABLE customers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    contact_id BIGINT NOT NULL,
    customer_number VARCHAR(50) NOT NULL,
    converted_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_customers PRIMARY KEY (id),
    CONSTRAINT uq_customers_contact UNIQUE (contact_id),
    CONSTRAINT uq_customers_number UNIQUE (customer_number),
    CONSTRAINT fk_customers_contact FOREIGN KEY (contact_id) REFERENCES contacts (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE conversions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    lead_id BIGINT NOT NULL,
    quote_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    converted_by BIGINT NOT NULL,
    converted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_conversions PRIMARY KEY (id),
    CONSTRAINT uq_conversions_lead UNIQUE (lead_id),
    CONSTRAINT uq_conversions_quote UNIQUE (quote_id),
    CONSTRAINT fk_conversions_lead FOREIGN KEY (lead_id) REFERENCES leads (id),
    CONSTRAINT fk_conversions_quote FOREIGN KEY (quote_id) REFERENCES quotes (id),
    CONSTRAINT fk_conversions_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_conversions_converted_by FOREIGN KEY (converted_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_conversions_customer_id ON conversions (customer_id);

CREATE TABLE audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor_user_id BIGINT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id BIGINT NOT NULL,
    action VARCHAR(60) NOT NULL,
    old_values JSON NULL,
    new_values JSON NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_audit_logs PRIMARY KEY (id),
    CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_logs_actor_time ON audit_logs (actor_user_id, created_at);

CREATE TABLE system_settings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    setting_key VARCHAR(100) NOT NULL,
    setting_value JSON NOT NULL,
    updated_by BIGINT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_system_settings PRIMARY KEY (id),
    CONSTRAINT uq_system_settings_key UNIQUE (setting_key),
    CONSTRAINT fk_system_settings_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE recipient_action_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT NOT NULL,
    purpose VARCHAR(40) NOT NULL,
    token_hash VARCHAR(128) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP NULL,
    revoked_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_recipient_action_tokens PRIMARY KEY (id),
    CONSTRAINT uq_recipient_action_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_recipient_action_tokens_recipient FOREIGN KEY (recipient_id) REFERENCES campaign_recipients (id),
    CONSTRAINT chk_recipient_action_tokens_purpose CHECK (purpose IN ('UNSUBSCRIBE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_recipient_action_tokens_recipient ON recipient_action_tokens (recipient_id, purpose);
