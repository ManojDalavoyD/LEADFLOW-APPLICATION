# LeadFlow — Business Rules

## 1. Roles, Ownership & Permissions
- **Campaign ownership:** Determined strictly by `campaigns.created_by`.
- **Campaign Manager agent performance:** Calculated strictly via `lead -> campaign -> campaign.created_by` (never `users.manager_id`).
- **Lead ownership:** `SALES_AGENT` may access only leads where `assigned_agent_id == currentUser.id`.
- **Self-approval prohibition:** A `CAMPAIGN_MANAGER` can never approve their own campaign.
- **Underwriter isolation:** `UNDERWRITER` cannot modify campaigns or sales leads.

## 2. Campaign Lifecycle Rules
- Allowed transitions:
  - `DRAFT -> PENDING_APPROVAL`
  - `PENDING_APPROVAL -> APPROVED | REJECTED | REQUESTED_CHANGES`
  - `REQUESTED_CHANGES -> PENDING_APPROVAL`
  - `APPROVED -> ACTIVE | CANCELLED`
  - `ACTIVE -> COMPLETED | CANCELLED`
- `REJECTED` and `REQUESTED_CHANGES` require a non-empty reason.
- Only `DRAFT` or `REQUESTED_CHANGES` campaigns can be edited directly.
- `end_date` must be strictly after `start_date`.
- Campaign cannot become `ACTIVE` before `APPROVED` or before `start_date`.
- Emails cannot be sent for `COMPLETED`, `CANCELLED`, `REJECTED`, `DRAFT`, `PENDING_APPROVAL`, or expired campaigns.

## 3. CSV Import & Validation Rules
- Required CSV columns: `full_name`, `email`, `phone`, `age`, `state`, `postal_code`.
- One invalid row never fails valid rows in the same file.
- Normalization & validation:
  - `full_name`: required, non-empty, length-bounded.
  - `email`: required, valid format, lowercased into `normalized_email`.
  - `phone`: required, country-isolated validator (supports Indian 10-digit mobile numbers `+91`/10-digit normalized consistently).
  - `age`: required integer within configured range (e.g., 18–100).
  - `state`: required, validated against supported state codes/names.
  - `postal_code`: required, country-isolated validator (6-digit Indian PIN).
- Duplicate detection:
  - Match on `normalized_email` OR `normalized_phone` against both existing `contacts` and earlier rows in the same CSV.
  - Mark as `DUPLICATE`; **never** silently overwrite an existing contact.
  - Retries are idempotent (`UNIQUE(campaign_id, contact_id)`).
- Exported CSV reports escape cells beginning with `=`, `+`, `-`, `@`, `\t`, or `\r` to prevent CSV formula injection.

## 4. Email, Tokens & Customer Response Rules
- Recipient tokens are cryptographically random (`SecureRandom`) and stored only as SHA-256 hashes (`token_hash`).
- One contact in two campaigns receives two distinct recipient tokens.
- Customer URLs never expose database IDs, email addresses, or phone numbers.
- Unsubscribe uses a separate `recipient_action_tokens` record (`purpose = UNSUBSCRIBE`).
- Raw link clicks (`LINK_CLICKED`) are **never** counted as valid customer responses.
- A valid customer response requires explicit `consent_given = true` and validated form fields.

## 5. Lead Creation & Assignment Rules
- MVP duplicate rule: prevent multiple active leads for the same `contact_id + campaign_id`. Repeat submission on the same campaign returns a safe confirmation without duplicating the lead.
- Round-robin assignment:
  - Query active `SALES_AGENT` accounts deterministically.
  - Lock cursor row in `system_settings` inside a MySQL transaction.
  - If no active Sales Agent exists, leave `assigned_agent_id = NULL` (visible in unassigned exception list).
- Marking a lead `LOST` requires a non-empty `lost_reason`.

## 6. Pricing, Quotes, Underwriting & Conversion Rules
- Demo calculation: `calculated_premium = base_premium × age_factor × coverage_factor`.
- Quote stores immutable snapshots (`customer_age_snapshot`, `base_premium`, `age_factor`, `coverage_factor`, `threshold_snapshot`, `pricing_rule_version`). Updating pricing rules never alters existing quotes.
- Default quote expiry: **30 days** from creation.
- If calculated premium or coverage exceeds the product threshold, quote status is `PENDING_UNDERWRITING`; otherwise auto-`APPROVED`.
- Underwriter rejection requires a mandatory `decision_reason`. All decisions append permanently to `underwriting_reviews`.
- Customer acceptance & conversion:
  - Only `APPROVED` quotes with `expires_at > now()` can be accepted/converted.
  - One lead can be converted only once (`UNIQUE(lead_id)` and `UNIQUE(quote_id)` in `conversions`, `UNIQUE(contact_id)` in `customers`).

## 7. Dashboard Metric Definitions
- `Delivery rate = Delivered / Sent × 100`
- `Bounce rate = Bounced / Sent × 100`
- `Unique click rate = Unique recipients with qualified clicks / Delivered × 100`
- `Response rate = Unique valid responses / Eligible recipients × 100`
- `Lead generation rate = Leads / Unique valid responses × 100`
- `Conversion rate = Converted eligible leads / Eligible leads × 100`
