# LeadFlow — System Architecture

## 1. Current Production Architecture (AWS Sydney `ap-southeast-2`)

```mermaid
flowchart LR
    User["Customer / Staff Browser"] -->|"HTTP :80"| Nginx["EC2 Docker: frontend (Nginx + React Vite SPA)"]
    Nginx -->|"Static SPA Bundle"| User
    Nginx -->|"/api/* & /actuator/* Proxy"| Backend["EC2 Docker: backend (Spring Boot 3.4 / Java 21)"]

    Backend -->|"JDBC + TLS (MySQL 8)"| RDS[("Amazon RDS MySQL\nap-southeast-2")]
    Backend -->|"AWS SDK v2 PutObject / GetObject"| S3[("Amazon S3 Private Bucket\nap-southeast-2 /campaigns/*")]
    Backend -->|"SMTP STARTTLS :587"| SES["Amazon SES\nemail-smtp.ap-southeast-2.amazonaws.com"]
    SM["AWS Secrets Manager\nap-southeast-2"] -.->|"DB Credentials & Runtime Config"| Backend
```

- **Compute (`EC2` + Docker Compose):** `docker-compose.demo.yml` runs `frontend` (`nginx:1.27-alpine` serving the Vite React 18 bundle) and `backend` (`eclipse-temurin:21-jre-alpine` running Spring Boot `prod` profile).
- **Database (`Amazon RDS`):** MySQL 8.x in `ap-southeast-2` with Flyway-managed 19-table schema (`V1__init_schema.sql`, `V2__reference_data.sql`) and `ddl-auto=validate`.
- **Secrets (`AWS Secrets Manager`):** Holds RDS database connection credentials and environment secrets injected at deploy time.
- **Storage (`Amazon S3`):** `StorageService` -> `S3StorageService` stores raw uploaded CSV files under `campaigns/<campaignId>/<uuid>-<filename>.csv` in a private `ap-southeast-2` bucket.
- **Messaging (`Amazon SES`):** `EmailService` -> `SmtpEmailService` dispatches campaign emails via `email-smtp.ap-southeast-2.amazonaws.com:587` using verified SES identities and region-scoped SMTP credentials.

---

## 2. End-to-End Campaign, CSV, Underwriting & Conversion Flow

```mermaid
flowchart TD
    CM["Campaign Manager"] -->|"1. Create DRAFT & Submit"| MM["Marketing Manager"]
    MM -->|"2. Approve & Activate"| Active["ACTIVE Campaign"]
    CM -->|"3. Upload Contact CSV"| CSV["CSV Validator + S3 Archive"]
    CSV -->|"ACCEPTED"| Recipients["campaign_recipients (PENDING)"]
    CSV -->|"REJECTED / DUPLICATE"| Report["Import Report (RDS + CSV Export)"]
    CM -->|"4. Send Campaign (SES)"| Email["Customer Email (/c/code?key=token)"]
    Public["Home Page (#campaigns)"] -->|"Request Quote Inquiry"| LeadAssign
    Email -->|"Submit Response"| LeadAssign["Transactional Round-Robin Lead Assignment"]
    LeadAssign --> SA["Sales Agent (/sales)"]
    SA -->|"Generate Quote (LFQ-...)"| Check{"Premium > Product Threshold?"}
    Check -->|"No (QUOTED)"| Convert["Convert Lead -> Customer & Policy"]
    Check -->|"Yes (PENDING_UNDERWRITING)"| UW["Underwriter Queue (/underwriting)"]
    UW -->|"Approve Quote"| Convert
    UW -->|"Reject Quote (with Reason)"| Rejected["Quote REJECTED (Visible to Sales Agent)"]
```

---

## 3. Backend Package Layout (`com.leadflow`)
```text
com.leadflow
├── config          # CORS, OpenAPI/Jackson, Async/Time/App properties
├── security        # JWT provider, filter, SecurityConfig, ownership helpers
├── auth            # Login, /me, change-password
├── user            # Employee accounts & hierarchical creation/activation rules
├── product         # HEALTH, MOTOR, LIFE product catalog
├── campaign        # Campaign lifecycle & approval workflow
├── contact         # Normalized customer contacts & duplicate checks
├── contactimport   # CSV parsing, row validation, S3 storage, JSON/CSV reports
├── recipient       # Cryptographic token generation/hashing, recipients, action tokens
├── email           # EmailService interface, SmtpEmailService (SES/Mailpit), HTML templates
├── response        # Public catalog, resolve/respond/unsubscribe endpoints & IP rate limiter
├── lead            # Lead management, activities, transactional round-robin assignment
├── pricing         # Configurable premium_rate_rules & calculation engine
├── quote           # Quote snapshots, 30-day expiry, threshold checks
├── underwriting    # Underwriting queue & permanent review history
├── customer        # Converted customer records
├── conversion      # Quote acceptance & atomic lead conversion
├── analytics       # Role-scoped analytics KPIs, funnels, status distributions & timelines
├── audit           # Audit log recording & Admin viewer API
└── common          # GlobalExceptionHandler, ApiError, pagination DTOs, PublicAppUrlService
```

---

## 4. Frontend Folder Structure (`frontend/src`)
```text
src/
├── api/            # Axios instance & endpoint modules
├── auth/           # AuthContext, token storage, role redirect helper
├── components/     # Sidebar, Header, DataTable, Modal, StatusBadge, CampaignDetailPanel, CampaignImportPanel
├── layouts/        # Authenticated CRM layout & Public layout
├── pages/
│   ├── public/     # HomePage hero + active campaigns, /c/:campaignCode response page, /unsubscribe
│   ├── admin/      # Dashboard, User Management, Application Settings
│   ├── marketing-manager/
│   ├── campaign-manager/
│   ├── sales-agent/
│   ├── underwriter/
│   └── shared/     # Unified AnalyticsPage (KPIs, Performance Funnel, StatusDonut, TimelineChart) & ProfilePage
├── routes/         # ProtectedRoute + role-aware router
└── styles/         # CRM theme CSS (#F7F4EC ivory, #244A73 navy, #DCEAF5 accent)
```
