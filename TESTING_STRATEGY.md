# LeadFlow — Testing Strategy

## 1. Testing Layers
1. **Backend Unit Tests (JUnit 5 + Mockito)**
   - Target **>=80% line/branch coverage** (verified via JaCoCo) across critical business services:
     - Auth & JWT validation
     - Campaign state machine & ownership rules
     - CSV row validation, normalization & duplicate detection
     - Recipient cryptographic token hashing, expiry & revocation
     - Email service adapter behavior
     - Public response processing & duplicate-lead prevention
     - Transactional round-robin Sales Agent assignment
     - Pricing calculation & quote expiry
     - Underwriting decisions & mandatory rejection reasons
     - Conversion & duplicate prevention
     - Role-scoped dashboard ownership calculations
2. **Backend Integration & Security Tests**
   - Spring Boot `@SpringBootTest` + MockMvc / TestRestTemplate against **Testcontainers MySQL 8**.
   - Verify Flyway migrations, Hibernate `validate`, JWT RBAC (including 401/403 negative cases), CSV import & report downloads, public endpoints, and end-to-end persistence.
3. **Frontend Tests (Vitest + React Testing Library)**
   - Test login, role-based navigation, campaign creation/approval, CSV upload & validation report rendering, public response form, lead management, and quote/underwriting UI flows.
4. **End-to-End Tests (Separate Repository: `leadflow-e2e-tests`)**
   - Playwright suite executing the full Campaign Creation → Approval → CSV Import → Mailpit Email → Customer Response → Lead Assignment → Quote → Underwriting → Conversion → Dashboard verification flow.

## 2. Quality Gates (Mandatory)
- Zero compilation errors (backend Maven + frontend Vite).
- Zero failing tests; never claim a test passed without executing it after the final edit.
- Zero broken Flyway migrations.
- Zero hardcoded production secrets or unauthenticated sensitive endpoints.
