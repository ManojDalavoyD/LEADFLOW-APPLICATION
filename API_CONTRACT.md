# LeadFlow — REST API Contract

All authenticated endpoints require `Authorization: Bearer <JWT>`. Controllers return DTOs (never JPA entities) and enforce both role permissions and record ownership.

## Error Response Shape
```json
{
  "timestamp": "2026-12-01T00:00:00Z",
  "status": 400,
  "error": "BAD_REQUEST",
  "code": "VALIDATION_ERROR",
  "message": "Human-readable error summary",
  "path": "/api/campaigns",
  "fieldErrors": {
    "endDate": "End date must be later than start date"
  }
}
```

## 1. Authentication (`/api/auth`)
- `POST /api/auth/login` — Public. Returns `{ token, expiresIn, user }`.
- `GET /api/auth/me` — Authenticated. Returns current user profile.
- `POST /api/auth/change-password` — Authenticated. Validates current password and updates BCrypt hash.

## 2. Users (`/api/users`)
- `GET /api/users` — `ADMIN`, `MARKETING_MANAGER` (scoped to relevant roles).
- `POST /api/users` — `ADMIN` (creates `MARKETING_MANAGER`, `UNDERWRITER`, etc.), `MARKETING_MANAGER` (creates `CAMPAIGN_MANAGER`, `SALES_AGENT` only).
- `GET /api/users/{id}` — `ADMIN`, `MARKETING_MANAGER` (scoped).
- `PATCH /api/users/{id}/status` — `ADMIN` (activate/deactivate).

## 3. Products (`/api/products`)
- `GET /api/products` — Authenticated. Lists active products (`HEALTH`, `MOTOR`, `LIFE`).

## 4. Campaigns (`/api/campaigns`)
- `GET /api/campaigns` — `ADMIN`, `MARKETING_MANAGER` (all), `CAMPAIGN_MANAGER` (own `created_by` only).
- `POST /api/campaigns` — `CAMPAIGN_MANAGER`.
- `GET /api/campaigns/{id}` — Owner `CAMPAIGN_MANAGER`, `MARKETING_MANAGER`, `ADMIN`.
- `PUT /api/campaigns/{id}` — Owner `CAMPAIGN_MANAGER` only when `DRAFT` or `REQUESTED_CHANGES`.
- `POST /api/campaigns/{id}/submit` — Owner `CAMPAIGN_MANAGER`.
- `POST /api/campaigns/{id}/approve` — `MARKETING_MANAGER` (cannot approve own campaign).
- `POST /api/campaigns/{id}/reject` — `MARKETING_MANAGER` (mandatory `reason`).
- `POST /api/campaigns/{id}/request-changes` — `MARKETING_MANAGER` (mandatory `reason`).
- `POST /api/campaigns/{id}/activate` — Owner `CAMPAIGN_MANAGER` or `MARKETING_MANAGER` (requires `APPROVED` and `today >= start_date`).
- `POST /api/campaigns/{id}/cancel` — Owner `CAMPAIGN_MANAGER` or `MARKETING_MANAGER` (from `APPROVED` or `ACTIVE`).

## 5. Contact Imports & Contacts (`/api/campaigns/{id}/imports`, `/api/imports/{id}`)
- `POST /api/campaigns/{id}/imports` — Owner `CAMPAIGN_MANAGER`. Multipart CSV upload.
- `GET /api/campaigns/{id}/imports` — Owner `CAMPAIGN_MANAGER`, `MARKETING_MANAGER`, `ADMIN`.
- `GET /api/imports/{id}/report` — Authorized campaign viewer.
- `GET /api/imports/{id}/report/download` — Complete validation report CSV (formula-safe).
- `GET /api/imports/{id}/report/rejected/download` — Rejected & duplicate rows CSV (formula-safe).
- `GET /api/campaigns/{id}/contacts` — Owner `CAMPAIGN_MANAGER`, `MARKETING_MANAGER`, `ADMIN`.

## 6. Email Distribution & Events
- `POST /api/campaigns/{id}/send` — Owner `CAMPAIGN_MANAGER` (campaign must be `APPROVED`/`ACTIVE` and not expired/cancelled/completed).
- `GET /api/campaigns/{id}/email-statistics` — Owner `CAMPAIGN_MANAGER`, `MARKETING_MANAGER`, `ADMIN`.
- `POST /api/email/provider-webhook` — Provider-authenticated webhook (validates signature/secret header).

## 7. Public Customer Endpoints (`/api/public`)
- `GET /api/public/campaigns/resolve?token={token}` — Public, rate-limited. Validates token hash, expiry, revocation, campaign status.
- `POST /api/public/campaigns/respond` — Public, rate-limited, idempotent. Validates consent + fields, records response, creates/reuses lead, assigns Sales Agent.
- `POST /api/public/unsubscribe` — Public, rate-limited. Validates dedicated `UNSUBSCRIBE` token hash.

## 8. Leads (`/api/leads`)
- `GET /api/leads` — `SALES_AGENT` (own assigned only), `CAMPAIGN_MANAGER` (from own campaigns), `MARKETING_MANAGER`, `ADMIN`.
- `GET /api/leads/{id}` — Enforces same ownership scope.
- `PATCH /api/leads/{id}/status` — Assigned `SALES_AGENT` (`LOST` requires `lostReason`).
- `POST /api/leads/{id}/activities` — Assigned `SALES_AGENT`.

## 9. Quotes & Underwriting
- `POST /api/leads/{id}/quotes` — Assigned `SALES_AGENT`.
- `GET /api/leads/{id}/quotes` — Authorized lead viewer.
- `GET /api/quotes/{id}` — Authorized lead viewer or `UNDERWRITER`.
- `GET /api/underwriting/queue` — `UNDERWRITER`.
- `POST /api/quotes/{id}/underwriting-decision` — `UNDERWRITER` (`REJECTED` requires `reason`).

## 10. Conversion (`/api/leads/{id}/convert`)
- `POST /api/leads/{id}/convert` — Assigned `SALES_AGENT`. Accepts `quoteId`, verifies `APPROVED` & unexpired quote, atomically creates `customer` + `conversion`.

## 11. Dashboards & Audit
- `GET /api/dashboard/admin` — `ADMIN`
- `GET /api/dashboard/marketing-manager` — `MARKETING_MANAGER`
- `GET /api/dashboard/campaign-manager` — `CAMPAIGN_MANAGER`
- `GET /api/dashboard/sales-agent` — `SALES_AGENT`
- `GET /api/dashboard/underwriter` — `UNDERWRITER`
- `GET /api/audit-logs` — `ADMIN`
