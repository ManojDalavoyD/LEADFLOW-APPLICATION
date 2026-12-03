# LeadFlow — Database Schema (MySQL 8.x + Flyway)

## 1. Entity-Relationship Diagram (Core Tables)

```mermaid
erDiagram
    users ||--o{ campaigns : creates
    users ||--o{ campaigns : approves
    products ||--o{ campaigns : categorizes
    campaigns ||--o{ contact_imports : receives
    campaigns ||--o{ campaign_recipients : targets
    contacts ||--o{ campaign_recipients : enrolled_in
    campaign_recipients ||--o{ email_messages : sends
    campaigns ||--o{ leads : generates
    contacts ||--o{ leads : linked_to
    users ||--o{ leads : assigned_to
    leads ||--o{ lead_activities : logs
    leads ||--o{ quotes : receives
    products ||--o{ quotes : prices
    quotes ||--o{ underwriting_reviews : reviewed_by
    users ||--o{ underwriting_reviews : decides
    contacts ||--o| customers : converts_to
    leads ||--o| conversions : completes
    quotes ||--o| conversions : accepted_for
    customers ||--o{ conversions : owns
```

## 2. Database Rules
- Engine: **MySQL 8.x** (`InnoDB`, `utf8mb4_unicode_ci`).
- Migrations managed exclusively by **Flyway** (`src/main/resources/db/migration`).
- Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate` (never `create-drop` in production).
- Target schema has **19 core tables**. Do not add extra tables without documented business justification.
- JSON columns use MySQL native `JSON` type.
- Foreign keys, unique constraints, and search indexes are mandatory.

## 2. Core Tables (19)

### 1. `users`
- `id` `BIGINT AUTO_INCREMENT PK`
- `full_name` `VARCHAR(150) NOT NULL`
- `email` `VARCHAR(255) NOT NULL UNIQUE`
- `password_hash` `VARCHAR(255) NOT NULL` (BCrypt)
- `phone` `VARCHAR(30)`
- `role` `VARCHAR(30) NOT NULL` (`ADMIN`, `MARKETING_MANAGER`, `CAMPAIGN_MANAGER`, `SALES_AGENT`, `UNDERWRITER`)
- `manager_id` `BIGINT NULL FK -> users(id)` *(organizational reporting only; never used for campaign ownership)*
- `is_active` `BOOLEAN NOT NULL DEFAULT TRUE`
- `created_at` `TIMESTAMP NOT NULL`
- `updated_at` `TIMESTAMP NOT NULL`

### 2. `products`
- `id` `BIGINT AUTO_INCREMENT PK`
- `product_code` `VARCHAR(30) NOT NULL UNIQUE` (`HEALTH`, `MOTOR`, `LIFE`)
- `product_name` `VARCHAR(100) NOT NULL`
- `description` `TEXT`
- `is_active` `BOOLEAN NOT NULL DEFAULT TRUE`

### 3. `campaigns`
- `id` `BIGINT AUTO_INCREMENT PK`
- `campaign_code` `VARCHAR(50) NOT NULL UNIQUE` (e.g., `LF-HLT-2026-001`)
- `name` `VARCHAR(200) NOT NULL`
- `description` `TEXT`
- `product_id` `BIGINT NOT NULL FK -> products(id)`
- `budget` `DECIMAL(15,2) NOT NULL`
- `start_date` `DATE NOT NULL`
- `end_date` `DATE NOT NULL`
- `status` `VARCHAR(30) NOT NULL` (`DRAFT`, `PENDING_APPROVAL`, `REQUESTED_CHANGES`, `APPROVED`, `REJECTED`, `ACTIVE`, `COMPLETED`, `CANCELLED`)
- `created_by` `BIGINT NOT NULL FK -> users(id)`
- `approved_by` `BIGINT NULL FK -> users(id)`
- `approved_at` `TIMESTAMP NULL`
- `rejection_reason` `TEXT NULL`
- `activated_at` `TIMESTAMP NULL`
- `completed_at` `TIMESTAMP NULL`
- `created_at` `TIMESTAMP NOT NULL`
- `updated_at` `TIMESTAMP NOT NULL`

### 4. `contacts`
- `id` `BIGINT AUTO_INCREMENT PK`
- `full_name` `VARCHAR(150) NOT NULL`
- `email` `VARCHAR(255) NOT NULL`
- `normalized_email` `VARCHAR(255) NOT NULL UNIQUE`
- `phone` `VARCHAR(30) NOT NULL`
- `normalized_phone` `VARCHAR(30) NOT NULL UNIQUE`
- `age` `INT NOT NULL`
- `state_code` `VARCHAR(20) NOT NULL`
- `postal_code` `VARCHAR(20) NOT NULL`
- `created_at` `TIMESTAMP NOT NULL`
- `updated_at` `TIMESTAMP NOT NULL`

### 5. `contact_imports`
- `id` `BIGINT AUTO_INCREMENT PK`
- `campaign_id` `BIGINT NOT NULL FK -> campaigns(id)`
- `uploaded_by` `BIGINT NOT NULL FK -> users(id)`
- `original_file_name` `VARCHAR(255) NOT NULL`
- `stored_file_key` `VARCHAR(500) NOT NULL`
- `total_rows` `INT NOT NULL DEFAULT 0`
- `accepted_count` `INT NOT NULL DEFAULT 0`
- `rejected_count` `INT NOT NULL DEFAULT 0`
- `duplicate_count` `INT NOT NULL DEFAULT 0`
- `import_status` `VARCHAR(30) NOT NULL`
- `validation_report` `JSON NOT NULL`
- `created_at` `TIMESTAMP NOT NULL`
- `completed_at` `TIMESTAMP NULL`

### 6. `campaign_recipients`
- `id` `BIGINT AUTO_INCREMENT PK`
- `campaign_id` `BIGINT NOT NULL FK -> campaigns(id)`
- `contact_id` `BIGINT NOT NULL FK -> contacts(id)`
- `token_hash` `VARCHAR(128) NOT NULL UNIQUE`
- `status` `VARCHAR(30) NOT NULL` (`PENDING`, `SENT`, `DELIVERED`, `BOUNCED`, `RESPONDED`, `UNSUBSCRIBED`)
- `email_address_snapshot` `VARCHAR(255) NOT NULL`
- `first_clicked_at` `TIMESTAMP NULL`
- `responded_at` `TIMESTAMP NULL`
- `token_expires_at` `TIMESTAMP NOT NULL`
- `revoked_at` `TIMESTAMP NULL`
- `created_at` `TIMESTAMP NOT NULL`
- **Constraints:** `UNIQUE (campaign_id, contact_id)`, `UNIQUE (token_hash)`.

### 7. `email_messages`
- `id` `BIGINT AUTO_INCREMENT PK`
- `recipient_id` `BIGINT NOT NULL FK -> campaign_recipients(id)`
- `provider` `VARCHAR(30) NOT NULL` (`MAILPIT`, `SES`)
- `provider_message_id` `VARCHAR(255) NULL`
- `recipient_email` `VARCHAR(255) NOT NULL`
- `subject` `VARCHAR(255) NOT NULL`
- `status` `VARCHAR(30) NOT NULL` (`QUEUED`, `SENT`, `DELIVERED`, `BOUNCED`, `FAILED`)
- `sent_at` `TIMESTAMP NULL`
- `delivered_at` `TIMESTAMP NULL`
- `bounced_at` `TIMESTAMP NULL`
- `error_message` `TEXT NULL`
- `created_at` `TIMESTAMP NOT NULL`

### 8. `campaign_events`
- `id` `BIGINT AUTO_INCREMENT PK`
- `campaign_id` `BIGINT NOT NULL FK -> campaigns(id)`
- `recipient_id` `BIGINT NULL FK -> campaign_recipients(id)`
- `event_type` `VARCHAR(40) NOT NULL` (`EMAIL_QUEUED`, `EMAIL_SENT`, `EMAIL_DELIVERED`, `EMAIL_BOUNCED`, `LINK_CLICKED`, `FORM_STARTED`, `FORM_SUBMITTED`, `UNSUBSCRIBED`, `LEAD_CREATED`, `QUOTE_GENERATED`, `CONVERTED`)
- `event_source` `VARCHAR(50) NOT NULL`
- `event_reference` `VARCHAR(255) NULL`
- `metadata` `JSON NULL`
- `occurred_at` `TIMESTAMP NOT NULL`

### 9. `campaign_responses`
- `id` `BIGINT AUTO_INCREMENT PK`
- `campaign_id` `BIGINT NOT NULL FK -> campaigns(id)`
- `recipient_id` `BIGINT NOT NULL FK -> campaign_recipients(id)`
- `contact_id` `BIGINT NOT NULL FK -> contacts(id)`
- `lead_id` `BIGINT NULL FK -> leads(id)`
- `submitted_name` `VARCHAR(150) NOT NULL`
- `submitted_email` `VARCHAR(255) NOT NULL`
- `submitted_phone` `VARCHAR(30) NOT NULL`
- `submitted_age` `INT NOT NULL`
- `submitted_coverage` `DECIMAL(15,2) NOT NULL`
- `consent_given` `BOOLEAN NOT NULL`
- `consent_at` `TIMESTAMP NOT NULL`
- `submitted_at` `TIMESTAMP NOT NULL`

### 10. `leads`
- `id` `BIGINT AUTO_INCREMENT PK`
- `contact_id` `BIGINT NOT NULL FK -> contacts(id)`
- `campaign_id` `BIGINT NULL FK -> campaigns(id)`
- `product_id` `BIGINT NOT NULL FK -> products(id)`
- `assigned_agent_id` `BIGINT NULL FK -> users(id)`
- `status` `VARCHAR(30) NOT NULL` (`NEW`, `CONTACTED`, `QUOTED`, `CONVERTED`, `LOST`)
- `source` `VARCHAR(50) NOT NULL`
- `lost_reason` `TEXT NULL`
- `created_at` `TIMESTAMP NOT NULL`
- `updated_at` `TIMESTAMP NOT NULL`
- `converted_at` `TIMESTAMP NULL`

### 11. `lead_activities`
- `id` `BIGINT AUTO_INCREMENT PK`
- `lead_id` `BIGINT NOT NULL FK -> leads(id)`
- `activity_type` `VARCHAR(40) NOT NULL`
- `description` `TEXT NOT NULL`
- `created_by` `BIGINT NULL FK -> users(id)`
- `created_at` `TIMESTAMP NOT NULL`

### 12. `premium_rate_rules`
- `id` `BIGINT AUTO_INCREMENT PK`
- `product_id` `BIGINT NOT NULL FK -> products(id)`
- `age_min` `INT NOT NULL`
- `age_max` `INT NOT NULL`
- `coverage_min` `DECIMAL(15,2) NOT NULL`
- `coverage_max` `DECIMAL(15,2) NOT NULL`
- `base_premium` `DECIMAL(15,2) NOT NULL`
- `age_factor` `DECIMAL(8,4) NOT NULL`
- `coverage_factor` `DECIMAL(8,4) NOT NULL`
- `version` `INT NOT NULL`
- `effective_from` `DATE NOT NULL`
- `effective_to` `DATE NULL`
- `is_active` `BOOLEAN NOT NULL DEFAULT TRUE`

### 13. `quotes`
- `id` `BIGINT AUTO_INCREMENT PK`
- `quote_number` `VARCHAR(50) NOT NULL UNIQUE`
- `lead_id` `BIGINT NOT NULL FK -> leads(id)`
- `product_id` `BIGINT NOT NULL FK -> products(id)`
- `created_by` `BIGINT NOT NULL FK -> users(id)`
- `customer_age_snapshot` `INT NOT NULL`
- `coverage_amount` `DECIMAL(15,2) NOT NULL`
- `base_premium` `DECIMAL(15,2) NOT NULL`
- `age_factor` `DECIMAL(8,4) NOT NULL`
- `coverage_factor` `DECIMAL(8,4) NOT NULL`
- `calculated_premium` `DECIMAL(15,2) NOT NULL`
- `threshold_snapshot` `DECIMAL(15,2) NOT NULL`
- `pricing_rule_version` `INT NOT NULL`
- `status` `VARCHAR(30) NOT NULL` (`PENDING_UNDERWRITING`, `APPROVED`, `REJECTED`, `EXPIRED`, `ACCEPTED`)
- `created_at` `TIMESTAMP NOT NULL`
- `expires_at` `TIMESTAMP NOT NULL`

### 14. `underwriting_reviews`
- `id` `BIGINT AUTO_INCREMENT PK`
- `quote_id` `BIGINT NOT NULL FK -> quotes(id)`
- `underwriter_id` `BIGINT NOT NULL FK -> users(id)`
- `decision` `VARCHAR(30) NOT NULL` (`APPROVED`, `REJECTED`)
- `decision_reason` `TEXT NULL`
- `reviewed_at` `TIMESTAMP NOT NULL`

### 15. `customers`
- `id` `BIGINT AUTO_INCREMENT PK`
- `contact_id` `BIGINT NOT NULL UNIQUE FK -> contacts(id)`
- `customer_number` `VARCHAR(50) NOT NULL UNIQUE`
- `converted_at` `TIMESTAMP NOT NULL`
- `created_at` `TIMESTAMP NOT NULL`

### 16. `conversions`
- `id` `BIGINT AUTO_INCREMENT PK`
- `lead_id` `BIGINT NOT NULL UNIQUE FK -> leads(id)`
- `quote_id` `BIGINT NOT NULL UNIQUE FK -> quotes(id)`
- `customer_id` `BIGINT NOT NULL FK -> customers(id)`
- `converted_by` `BIGINT NOT NULL FK -> users(id)`
- `converted_at` `TIMESTAMP NOT NULL`

### 17. `audit_logs`
- `id` `BIGINT AUTO_INCREMENT PK`
- `actor_user_id` `BIGINT NULL FK -> users(id)`
- `entity_type` `VARCHAR(60) NOT NULL`
- `entity_id` `BIGINT NOT NULL`
- `action` `VARCHAR(60) NOT NULL`
- `old_values` `JSON NULL`
- `new_values` `JSON NULL`
- `created_at` `TIMESTAMP NOT NULL`

### 18. `system_settings`
- `id` `BIGINT AUTO_INCREMENT PK`
- `setting_key` `VARCHAR(100) NOT NULL UNIQUE`
- `setting_value` `JSON NOT NULL`
- `updated_by` `BIGINT NULL FK -> users(id)`
- `updated_at` `TIMESTAMP NOT NULL`

### 19. `recipient_action_tokens`
- `id` `BIGINT AUTO_INCREMENT PK`
- `recipient_id` `BIGINT NOT NULL FK -> campaign_recipients(id)`
- `purpose` `VARCHAR(40) NOT NULL` (`UNSUBSCRIBE`)
- `token_hash` `VARCHAR(128) NOT NULL UNIQUE`
- `expires_at` `TIMESTAMP NOT NULL`
- `used_at` `TIMESTAMP NULL`
- `revoked_at` `TIMESTAMP NULL`
- `created_at` `TIMESTAMP NOT NULL`
