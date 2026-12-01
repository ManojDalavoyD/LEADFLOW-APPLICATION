# LeadFlow — System Architecture

## 1. High-Level Architecture (Modular Monolith)
```text
React JS SPA (Vite)
  └── Axios REST Client (JWT Bearer for employees; token query/body for public links)
        │
        ▼
Spring Boot 3.x Backend (Java 21)
  ├── Security & JWT Filter + Role/Ownership Guards
  ├── Thin REST Controllers (DTOs + Bean Validation)
  ├── Transactional Services (Business Rules + Audit Logging)
  ├── Provider Abstractions:
  │     ├── EmailService  ──▶ Mailpit SMTP (local) | Amazon SES (prod)
  │     └── StorageService ─▶ Local Filesystem (local) | Private Amazon S3 (prod)
  └── Spring Data JPA Repositories
        │
        ▼
MySQL 8.x (Flyway-managed 19-table schema)
```

## 2. Backend Package Layout (`com.leadflow`)
```text
com.leadflow
├── config          # CORS, OpenAPI/Jackson, Async/Time/App properties
├── security        # JWT provider, filter, SecurityConfig, ownership helpers
├── auth            # Login, /me, change-password
├── user            # Employee accounts & activation management
├── product         # HEALTH, MOTOR, LIFE product catalog
├── campaign        # Campaign lifecycle & approval workflow
├── contact         # Normalized customer contacts & duplicate checks
├── contactimport   # CSV parsing, row validation, JSON report, CSV export
├── recipient       # Cryptographic token generation/hashing, recipients, action tokens
├── email           # EmailService interface, Mailpit/SES adapters, HTML templates, webhook
├── response        # Public resolve/respond/unsubscribe endpoints & rate limiting
├── lead            # Lead management, activities, transactional round-robin assignment
├── pricing         # Configurable premium_rate_rules & calculation engine
├── quote           # Quote snapshots, 30-day expiry, threshold checks
├── underwriting    # Underwriting queue & permanent review history
├── customer        # Converted customer records
├── conversion      # Quote acceptance & atomic lead conversion
├── dashboard       # Role-scoped dashboard queries & metric formulas
├── audit           # Audit log recording & Admin viewer API
└── common          # GlobalExceptionHandler, ApiError, pagination DTOs, utilities
```

### Controller & Layer Rules
- Controllers remain thin and **never** return JPA entities directly; use DTOs.
- All business logic, state-machine validation, and transactions live in `@Service` classes.
- Every sensitive mutation writes to `audit_logs`.

## 3. Frontend Folder Structure (`frontend/src`)
```text
src/
├── api/            # Axios instance & endpoint modules
├── auth/           # AuthContext, token storage, role redirect helper
├── components/     # Reusable Sidebar, Header, DataTable, DashboardCard, Modal, StatusBadge, Pagination, Toast
├── layouts/        # Authenticated CRM layout & Public layout
├── pages/
│   ├── public/     # Landing page, /c/:campaignCode response page, confirmation, /unsubscribe
│   ├── admin/
│   ├── marketing-manager/
│   ├── campaign-manager/
│   ├── sales-agent/
│   └── underwriter/
├── hooks/
├── routes/         # ProtectedRoute + role-aware router
├── types/          # JSDoc / constant enums (roles, statuses)
├── utils/          # Formatting, validation schemas (Zod)
└── styles/         # CRM theme CSS (#F7F4EC ivory, #244A73 navy, #DCEAF5 light blue, #FFFEFA card)
```

## 4. Public Response & Security Flow
- Customer clicks `https://<host>/c/<campaignCode>?key=<RAW_TOKEN>`.
- React calls `GET /api/public/campaigns/resolve?token=...` (no employee JWT).
- Backend hashes `<RAW_TOKEN>` with SHA-256 and looks up `campaign_recipients.token_hash`, verifying campaign status, expiry, revocation, and unsubscribe state.
- Link clicks record `LINK_CLICKED` only—never counted as a valid customer response.
- Customer form submission (`POST /api/public/campaigns/respond`) requires explicit consent, validates inputs, applies rate limiting, creates/reuses lead per duplicate rules, and assigns an active Sales Agent via transactional round-robin.
