# LeadFlow — Low-Level Design (LLD)

## 1. Module & Class Design (`backend/src/main/java/com/leadflow`)

### 1.1 Security & Authentication (`com.leadflow.security`)
- **`JwtService`**:
  - Validates `JwtProperties.secret` (>= 32 bytes UTF-8) and builds an HMAC-SHA256 `SecretKey`.
  - `generateToken(User)` issues a stateless JWT with `sub` (email), `uid` (user ID), `role` (`Role.name()`), `iat`, and `exp` (default `3600s`).
  - `parseClaims(String)` verifies signature and expiration.
- **`JwtAuthenticationFilter`** (`OncePerRequestFilter`):
  - Extracts `Authorization: Bearer <token>`, parses claims, loads active `LeadFlowUserDetails` via `LeadFlowUserDetailsService`, and populates `SecurityContextHolder`.
- **`UserService`** (`com.leadflow.user`):
  - Enforces hierarchical user creation:
    - `ADMIN_CREATABLE_ROLES`: `MARKETING_MANAGER`, `UNDERWRITER`
    - `MARKETING_TEAM_ROLES`: `CAMPAIGN_MANAGER`, `SALES_AGENT`
  - Throws `403 ROLE_CREATION_FORBIDDEN` for any disallowed role pair.

```mermaid
sequenceDiagram
    participant C as React (httpClient.js)
    participant F as JwtAuthenticationFilter
    participant J as JwtService
    participant Ctrl as UnderwritingController
    C->>F: GET /api/underwriting/queue + Bearer JWT
    F->>J: parseClaims(token)
    J-->>F: Claims(sub, uid, role=UNDERWRITER)
    F->>Ctrl: SecurityContext populated
    Ctrl->>Ctrl: @PreAuthorize("hasRole('UNDERWRITER')")
    Ctrl-->>C: 200 OK (List<UnderwritingQueueItemDto>)
```

---

### 1.2 Campaign Lifecycle & Unique Code Generation (`com.leadflow.campaign`)
- **`CampaignService`**:
  - `generateUniqueCode(ProductCode)` uses `SecureRandom` (`CODE_RANDOM`) to generate `LF-<PREFIX>-<YEAR>-<NNN>` (6-digit fallback), verified via `campaignRepository.existsByCampaignCode(candidate)`.
  - State transitions:
    `DRAFT` -> `PENDING_APPROVAL` -> `APPROVED` -> `ACTIVE` -> `COMPLETED` / `CANCELLED` (or `REJECTED` / `REQUESTED_CHANGES` -> `PENDING_APPROVAL`).

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> PENDING_APPROVAL : Submit
    PENDING_APPROVAL --> APPROVED : Approve (MM)
    PENDING_APPROVAL --> REJECTED : Reject (MM)
    PENDING_APPROVAL --> REQUESTED_CHANGES : Request Changes (MM)
    REQUESTED_CHANGES --> PENDING_APPROVAL : Resubmit (CM)
    APPROVED --> ACTIVE : Activate (MM)
    ACTIVE --> COMPLETED : Complete
    ACTIVE --> CANCELLED : Cancel
```

---

### 1.3 CSV Validation & S3 Streaming (`com.leadflow.contactimport` & `com.leadflow.storage`)
- **`ContactImportController`**: `POST /api/campaigns/{campaignId}/imports` (`201 Created`, `CAMPAIGN_MANAGER`), `GET /api/imports/{importId}/report`, `GET /api/imports/{importId}/report/download`, `GET /api/imports/{importId}/report/rejected/download`.
- **`ContactImportService`**:
  1. Streams raw `.csv` to **`StorageService.store("campaigns/" + campaignId, originalFilename, stream)`**.
  2. In `prod`, **`S3StorageService`** spools input to a temporary file (`Files.createTempFile`), uploads via AWS SDK v2 `s3Client.putObject(...)` to private S3 (`campaigns/<campaignId>/<uuid>-<filename>.csv`), and deletes the temp file in `finally`.
  3. Validates each CSV row (required headers `full_name,email,phone,age,state,postal_code`, email format, Indian mobile normalization, age bounds, intra-CSV and DB duplicate checks against `contacts.normalized_email` / `contacts.normalized_phone`).
  4. Persists `ContactImport` counts (`acceptedCount`, `rejectedCount`, `duplicateCount`) and enrolls `ACCEPTED` contacts into `campaign_recipients` (`PENDING`).

---

### 1.4 Email Distribution & Public Token Flow (`com.leadflow.email`, `com.leadflow.recipient`, `com.leadflow.response`)

```mermaid
sequenceDiagram
    participant CM as Campaign Manager
    participant Dist as CampaignDistributionService
    participant Tok as RecipientTokenService
    participant SES as SmtpEmailService (SES :587)
    participant Pub as PublicResponseController
    CM->>Dist: POST /api/campaigns/{id}/send
    Dist->>Tok: issueResponseToken(recipient, expiresAt)
    Tok-->>Dist: RAW_TOKEN (stores SHA-256 token_hash in RDS)
    Dist->>SES: sendCampaignEmail(to, subject, htmlWithLink)
    SES-->>Dist: EmailDispatchResult("SES", messageId)
    Note over Pub: Customer clicks /c/{code}?key=RAW_TOKEN
    Pub->>Pub: rateLimiter.checkLimit(clientIp)
    Pub-->>CM: Form submit -> createOrReuseLeadFromPublicInquiry()
```

- **`CampaignDistributionService`**:
  - Queries `recipientRepository.findByCampaignIdAndStatus(campaignId, RecipientStatus.PENDING)`.
  - Calls `SmtpEmailService.sendCampaignEmail(...)` (`email-smtp.ap-southeast-2.amazonaws.com:587`, STARTTLS) and updates `EmailMessage` (`SENT` or `FAILED`) + `CampaignRecipient` (`SENT`).
  - Re-sending is idempotent because `SENT` recipients are no longer `PENDING`.
- **`PublicCatalogService.submitPublicInquiry(...)`**:
  - Validates `consentGiven == true`, normalizes Indian 10-digit mobile (`+91...`), creates/reuses `Contact`, calls `leadAssignmentService.createOrReuseLeadFromPublicInquiry(contact, campaign)` (transactional round-robin across active `SALES_AGENT` users), and logs `FORM_SUBMITTED` (`PUBLIC_HOME`).

---

### 1.5 Pricing, Underwriting & Atomic Conversion (`com.leadflow.quote`, `com.leadflow.underwriting`, `com.leadflow.conversion`)
- **`QuoteDto`**: Captures immutable pricing snapshots: `quoteNumber` (`LFQ-...`), `basePremium`, `ageFactor`, `coverageFactor`, `calculatedPremium`, `thresholdSnapshot`, `pricingRuleVersion`, `status`, and `expiresAt`.
- **Threshold Routing**:
  - If `calculatedPremium <= thresholdSnapshot` -> `QuoteStatus.QUOTED` (Sales Agent can convert directly).
  - If `calculatedPremium > thresholdSnapshot` -> `QuoteStatus.PENDING_UNDERWRITING` (appears in `GET /api/underwriting/queue` with `Exceeds Threshold`).
- **`UnderwritingController`**:
  - `POST /api/quotes/{id}/underwriting-decision` (`UNDERWRITER` only) records `APPROVED` or `REJECTED` with a mandatory `reason` in `underwriting_reviews`.
- **`ConversionService`**:
  - `@Transactional` conversion updates `leads.status = 'CONVERTED'`, creates/links `customers`, inserts `conversions` with a `UUID` reference, and records an entry in `audit_logs`.

---

## 2. Frontend Low-Level Design (`frontend/src`)
- **`api/httpClient.js`**: Axios instance (`timeout: 15000`) with a request interceptor calling `tokenProvider()` to inject `Authorization: Bearer ${token}`.
- **`api/analyticsApi.js`**: Maps each role to its dedicated analytics endpoint:
  - `ADMIN` -> `/api/analytics/admin`
  - `MARKETING_MANAGER` -> `/api/analytics/marketing-manager`
  - `CAMPAIGN_MANAGER` -> `/api/analytics/campaign-manager`
  - `SALES_AGENT` -> `/api/analytics/sales-agent`
  - `UNDERWRITER` -> `/api/analytics/underwriter`
- **`pages/shared/AnalyticsPage.jsx`**:
  - Renders filter bar (`From`, `To`, `Campaign`, `Product`, `Sales agent`), KPI cards, `HorizontalBars` (Performance funnel), **`StatusDonut`** (dynamic SVG donut using `strokeDasharray` / `strokeDashoffset`), and `TimelineChart` (`Activity over time`).
- **`pages/public/HomePage.jsx`**:
  - Fetches `GET /api/public/campaigns`, renders `HEALTH`/`MOTOR`/`LIFE` offer cards, and submits `POST /api/public/campaigns/{code}/inquire` via React Hook Form + Zod (`inquirySchema`).

---

## 3. Database & Testing Low-Level Summary
- **Schema (`V1__init_schema.sql`, `V2__reference_data.sql`):** 19 tables with `UNIQUE` constraints on `contacts.normalized_email`, `contacts.normalized_phone`, `campaigns.campaign_code`, and `campaign_recipients.token_hash`.
- **Quality Gates:**
  - Backend: **JUnit 5 + JaCoCo `0.8.12`** enforcing `LINE COVEREDRATIO >= 0.80` on 13 core services (`backend/pom.xml`).
  - Frontend: **Vitest `3.2.7` + React Testing Library** (`18` files, `39` tests).
  - E2E & Live API: **Playwright** (`140` tests across `6` suites in `e2e/tests/`, HTML report at `e2e/playwright-report/index.html`).
