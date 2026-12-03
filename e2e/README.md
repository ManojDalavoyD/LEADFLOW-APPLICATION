# LeadFlow End-to-End & API Playwright Suite (`e2e/`)

Comprehensive Playwright test suite (138 tests across 6 modular spec files) covering public pages, RBAC security matrix, campaign & CSV S3 workflows, AWS SES email safeguards, full Sales & Underwriting end-to-end flows, and all 5 role Analytics dashboards & Admin APIs.

## Report Name & Location
- **Report Name:** Playwright HTML Test Report (`index.html`)
- **Report Location:** `e2e/playwright-report/index.html`
- **Open Report Locally:**
  ```powershell
  cd e2e
  npm run report
  ```

## Test Suites (`e2e/tests/`)
1. `01-public-smoke.spec.ts` — Home page hero & active campaigns, inquiry consent/validation, protected route redirects, public API health & error checks.
2. `02-auth-and-rbac-matrix.spec.ts` — UI & API login/profile for all 5 roles plus 37-case unauthenticated (`401`) and cross-role RBAC (`403`) matrix.
3. `03-campaign-and-csv-workflows.spec.ts` — Campaign creation/editing, approval/rejection/request-changes flows, CSV validation (`ACCEPTED`, `REJECTED`, `DUPLICATE`), S3 batch upload & report downloads.
4. `04-email-distribution-and-ses.spec.ts` — Email statistics, `DRAFT` send guard, idempotent send, RBAC guards, and UI Send Campaign flow.
5. `05-sales-and-underwriting-e2e.spec.ts` — Full Underwriter end-to-end lifecycle (Campaign Start -> Lead -> Above-Threshold Quote -> Underwriting Queue -> Approve/Reject -> Conversion) + Quote pricing matrix across ages & coverages.
6. `06-analytics-and-admin-apis.spec.ts` — All 5 role Analytics dashboards (`StatusDonut`, KPIs, funnels) & product-filtered APIs, User Management, Settings, Pricing Thresholds, and Audit Logs.

## Run Against Live EC2 (`http://16.179.171.109`)
```powershell
cd e2e
$env:BASE_URL="http://16.179.171.109"
$env:ADMIN_EMAIL="<admin-email>"
$env:ADMIN_PASSWORD="<admin-password>"
npm test
npm run report
```

## Seed Demo Data into RDS
```powershell
npm run seed:demo
```
Supports `SEED_CAMPAIGNS` and `SEED_LEADS_PER_CAMPAIGN` environment variables.
