# LeadFlow — Architecture Design

## 1. Architectural Style
LeadFlow is designed as a **Modular Monolith** deployed on **AWS Sydney (`ap-southeast-2`)**.
- **Why Modular Monolith:** All 5 role workflows (Campaigns, CSV Import, Email, Leads, Quoting, Underwriting, Conversion) require strong ACID consistency across `leads`, `quotes`, `underwriting_reviews`, `customers`, `conversions`, and `audit_logs`. Packaging domain modules cleanly inside `com.leadflow.<domain>` preserves clear boundaries without distributed-transaction overhead or unnecessary cloud cost.

---

## 2. Cloud & Runtime Architecture (`ap-southeast-2`)

```mermaid
flowchart LR
    Browser["User / Staff Browser"] -->|"HTTP :80"| Nginx["EC2 Docker: frontend (Nginx + React 18 Vite SPA)"]
    Nginx -->|"Static SPA Bundle"| Browser
    Nginx -->|"/api/* & /actuator/* Proxy"| Backend["EC2 Docker: backend (Spring Boot 3.4 / Java 21)"]

    Backend -->|"JDBC :3306"| RDS[("Amazon RDS MySQL 8\n19-Table Flyway Schema")]
    Backend -->|"AWS SDK v2 Put/GetObject"| S3[("Amazon S3 Private Bucket\ncampaigns/*")]
    Backend -->|"SMTP STARTTLS :587"| SES["Amazon SES\nemail-smtp.ap-southeast-2.amazonaws.com"]
    SM["AWS Secrets Manager\nap-southeast-2"] -.->|"RDS & Runtime Secrets"| Backend
```

### Infrastructure Responsibilities
- **EC2 + Docker Compose (`docker-compose.demo.yml`):**
  - `frontend` (`nginx:1.27-alpine`): Serves the Vite React Static SPA Bundle and reverse-proxies `/api/*` and `/actuator/*` to `backend:8080`.
  - `backend` (`eclipse-temurin:21-jre-alpine`, `prod` profile): Stateless REST API.
- **Amazon RDS MySQL 8:** 19-table Flyway-managed schema (`V1__init_schema.sql`, `V2__reference_data.sql`) with `ddl-auto=validate`, restricted to the EC2 Security Group on port `3306`.
- **Private Amazon S3:** Archives raw uploaded CSV files under `campaigns/<campaignId>/<uuid>-<filename>.csv` via `S3StorageService` (Block Public Access enabled).
- **AWS Secrets Manager:** Holds RDS database connection credentials and runtime secrets.
- **Amazon SES (`ap-southeast-2`):** Dispatches outbound campaign emails over SMTP `:587` STARTTLS using verified identities.

---

## 3. Application Layering & Provider Abstractions
- **Frontend (`frontend/src`):** `layouts/` -> `routes/` (`ProtectedRoute`) -> role `pages/` + shared `AnalyticsPage` (`StatusDonut`, `HorizontalBars`, `TimelineChart`) -> `api/httpClient.js` (Axios JWT interceptor).
- **Backend (`com.leadflow`):** Thin `@RestController`s (DTOs + Bean Validation) -> `@Service` layer (state machines, business rules, `@Transactional`) -> Spring Data JPA repositories -> `audit_logs`.
- **Swappable Providers:**
  - `StorageService` -> `LocalStorageService` (`local`) | `S3StorageService` (`prod`).
  - `EmailService` -> `SmtpEmailService` targeting Mailpit (`local`) | Amazon SES (`prod`).

---

## 4. Security & Data Integrity Design
- **Stateless Authentication & RBAC:** HMAC-SHA256 JWT (`JwtService` + `JwtAuthenticationFilter`) + hierarchical user creation (`UserService`) + endpoint-level `@PreAuthorize` guards.
- **Public Link Security:** `RecipientTokenService` generates `SecureRandom` tokens and stores only **SHA-256 `token_hash`** in `campaign_recipients`, protected by an IP rate limiter (`429`).
- **Data Integrity:** `UNIQUE` normalized email/phone constraints on `contacts`, immutable pricing snapshots on `quotes`, threshold-gated underwriting (`PENDING_UNDERWRITING`), and atomic `@Transactional` conversions (`ConversionService`).

---

## 5. Related Design Documents
- [ARCHITECTURE.md](ARCHITECTURE.md) — System & package overview
- [HIGH_LEVEL_DESIGN.md](HIGH_LEVEL_DESIGN.md) — HLD, AWS flowcharts, and ER diagram
- [LOW_LEVEL_DESIGN.md](LOW_LEVEL_DESIGN.md) — Class specs, sequence diagrams, and state machines
- [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) — 19-table MySQL schema & ER diagram
- [DEPLOYMENT.md](DEPLOYMENT.md) — EC2 Docker, S3, Secrets Manager, RDS, and SES setup
