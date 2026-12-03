# LeadFlow E2E Test Suite (`e2e/`)

End-to-end Playwright test suite covering all LeadFlow user roles, workflows, CSV validation/filtering, Analytics, Admin Settings, Home Page public inquiries, and RBAC.

## Run Against Local Docker Compose
```bash
npm install
npx playwright install chromium
npm test
npm run report
```

## Run Against Hosted EC2 / CloudFront
```bash
# PowerShell
$env:BASE_URL="http://16.179.171.109"
$env:API_BASE_URL="http://16.179.171.109/api"
$env:ADMIN_EMAIL="<your-admin-email>"
$env:ADMIN_PASSWORD="<your-admin-password>"
npm test
```

## Seed Realistic Demo Data Into RDS (So Live Site Is Not Blank)
```bash
$env:BASE_URL="http://16.179.171.109"
$env:ADMIN_EMAIL="<your-admin-email>"
$env:ADMIN_PASSWORD="<your-admin-password>"
$env:DEMO_STAFF_PASSWORD="<password-for-demo-staff>"
npm run seed:demo
```
