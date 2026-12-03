# LeadFlow — High-Level Design (HLD)

## 1. Executive Summary
**LeadFlow** is a full-stack Insurance Campaign, Lead Management, Underwriting, and Customer Conversion CRM deployed on **AWS Sydney (`ap-southeast-2`)**. It connects marketing campaign execution with sales quoting, risk-based underwriting governance, and role-scoped analytics inside a single auditable modular monolith.

---

## 2. System Context & AWS Infrastructure (`ap-southeast-2`)

```mermaid
flowchart LR
    User["Customer / Staff Browser"] -->|"HTTP :80"| Nginx["EC2 Docker: frontend (Nginx + React 18 Vite SPA)"]
    Nginx -->|"Static SPA Bundle"| User
    Nginx -->|"/api/* & /actuator/* Proxy"| Backend["EC2 Docker: backend (Spring Boot 3.4 / Java 21)"]

    Backend -->|"JDBC Port 3306"| RDS[("Amazon RDS MySQL 8\n19-Table Flyway Schema")]
    Backend -->|"AWS SDK v2 (Put/GetObject)"| S3[("Amazon S3 Private Bucket\ncampaigns/*")]
    Backend -->|"SMTP STARTTLS :587"| SES["Amazon SES\nemail-smtp.ap-southeast-2.amazonaws.com"]
    SM["AWS Secrets Manager\nap-southeast-2"] -.->|"RDS & Runtime Secrets"| Backend
```

### Infrastructure Components
| Layer | Technology | Role in LeadFlow |
| :--- | :--- | :--- |
| **Compute** | Amazon EC2 + Docker Compose (`docker-compose.demo.yml`) | Runs `frontend` (`nginx:1.27-alpine`) and `backend` (`eclipse-temurin:21-jre-alpine`, `prod` profile). |
| **Frontend** | React 18, Vite, Axios, React Router, Zod | Serves the Static SPA Bundle, role-scoped CRM portals, and dynamic SVG analytics (`StatusDonut`, `HorizontalBars`, `TimelineChart`). |
| **Backend** | Java 21, Spring Boot 3.4.3, Spring Security, JPA | Modular monolith handling RBAC, CSV validation, email distribution, round-robin assignment, pricing, underwriting, and analytics. |
| **Database** | Amazon RDS MySQL 8 (`InnoDB`, `utf8mb4_unicode_ci`) | Managed relational persistence validated by Flyway (`ddl-auto=validate`). |
| **Object Storage** | Private Amazon S3 (`ap-southeast-2`) | Archives raw uploaded contact CSVs under `campaigns/<campaignId>/<uuid>-<filename>.csv`. |
| **Secrets** | AWS Secrets Manager (`ap-southeast-2`) | Stores RDS database connection credentials and runtime secrets. |
| **Email** | Amazon SES SMTP (`:587` STARTTLS) | Dispatches personalized campaign emails with SHA-256 protected response links. |

---

## 3. Personas & Hierarchical RBAC

| Role | Responsibilities | Account Creation Authority |
| :--- | :--- | :--- |
| **`ADMIN`** | System configuration, pricing thresholds, public URL, audit logs, org analytics | Creates `MARKETING_MANAGER`, `UNDERWRITER` |
| **`MARKETING_MANAGER`** | Approves/activates/rejects campaigns, views all leads & department analytics | Creates `CAMPAIGN_MANAGER`, `SALES_AGENT` |
| **`CAMPAIGN_MANAGER`** | Creates/edits campaigns, imports CSVs (S3), sends SES campaigns, tracks relationships | None |
| **`SALES_AGENT`** | Works assigned leads, logs activities, generates quotes (`LFQ-...`), converts eligible leads | None |
| **`UNDERWRITER`** | Reviews above-threshold (`Exceeds Threshold`) quotes and approves/rejects with mandatory reason | None |

---

## 4. End-to-End Business & Underwriting Flow

```mermaid
flowchart TD
    CM["Campaign Manager"] -->|"Create DRAFT & Submit"| MM["Marketing Manager"]
    MM -->|"Approve & Activate"| Active["ACTIVE Campaign (LF-HLT/MTR/LIF-YYYY-NNN)"]
    CM -->|"Upload CSV"| CSV["CSV Validator + S3 Archive (campaigns/*)"]
    CSV -->|"ACCEPTED"| Recip["campaign_recipients (PENDING)"]
    CSV -->|"REJECTED / DUPLICATE"| Rpt["Downloadable Reports (RDS)"]
    CM -->|"Send Campaign (Amazon SES)"| Mail["Email with /c/code?key=RAW_TOKEN"]
    Home["Public Home Page (/)"] -->|"Request Quote Inquiry"| Assign
    Mail -->|"Submit Response Form"| Assign["Transactional Round-Robin Lead Assignment"]
    Assign --> SA["Sales Agent (/sales)"]
    SA -->|"Generate Quote (LFQ-...)"| Gate{"Premium > Product Threshold?"}
    Gate -->|"No (QUOTED)"| Conv["Convert Lead -> Customer & Conversion"]
    Gate -->|"Yes (PENDING_UNDERWRITING)"| UW["Underwriter Queue (/underwriting)"]
    UW -->|"Approve Quote"| Conv
    UW -->|"Reject Quote (with Reason)"| Block["Conversion Blocked & Logged"]
```

---

## 5. Entity-Relationship (ER) Diagram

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

---

## 6. Security, Traceability & Key Generation Design
- **Stateless JWT Auth:** `JwtService` signs HMAC-SHA256 tokens (`sub`, `uid`, `role`, `exp`), attached by Axios as `Authorization: Bearer <token>` and verified per request by `JwtAuthenticationFilter`.
- **Unique Business Keys:**
  - **Campaigns:** `SecureRandom` generates `LF-<PRODUCT>-<YEAR>-<NNN>` (`CampaignService`).
  - **Email Links:** `RecipientTokenService` generates `SecureRandom` tokens and stores only **SHA-256 `token_hash`** in `campaign_recipients`.
  - **Quotes & Conversions:** Immutable `LFQ-...` quote snapshots and `UUID` conversion references (`ConversionService`).
- **Abuse & Duplicate Protection:** IP rate limiting (`429`) on public endpoints and database `UNIQUE` constraints on `contacts.normalized_email` and `contacts.normalized_phone`.

---

## 7. Quality Assurance & Verification Gates
- **Backend (JUnit 5 + JaCoCo `0.8.12`):** Enforces **>= 80% line coverage** on core domain services (`.\mvnw.cmd verify`).
- **Frontend (Vitest + React Testing Library):** `18` test files (`39` tests) + Vite production build.
- **End-to-End & Live API (Playwright):** `140` automated UI & API tests across 6 suites (`e2e/playwright-report/index.html`) verified against the live EC2 deployment.
