# LeadFlow — Insurance Campaign, Lead & Customer Conversion Platform

LeadFlow is a modular monolith insurance CRM managing the full acquisition lifecycle:
**Campaign Creation → Campaign Approval → CSV Contact Import & Validation → Email Distribution (Mailpit / Amazon SES) → Public Customer Response → Transactional Round-Robin Lead Assignment → Quote Generation & Underwriting → Customer Conversion → Role-Scoped Analytics.**

## Architecture & Stack
- **Backend (`backend/`):** Java 21, Spring Boot 3.4.3, Spring Security (JWT + RBAC), Spring Data JPA, Flyway, Spring Mail, OpenAPI/Swagger, Maven Wrapper (`mvnw` / `mvnw.cmd`).
- **Frontend (`frontend/`):** React 18 (JavaScript `.js`/`.jsx`), Vite, React Router, Axios, React Hook Form, Zod, Vitest + Testing Library.
- **Database:** MySQL 8.0 (`InnoDB`, `utf8mb4_unicode_ci`), 19-table Flyway schema (`V1__init_schema.sql` + `V2__reference_data.sql`).
- **Email & Storage:** Mailpit SMTP locally / Amazon SES in production; local filesystem locally / private Amazon S3 in production.

For full specifications, see [PROJECT_CONTEXT.md](PROJECT_CONTEXT.md), [ARCHITECTURE.md](ARCHITECTURE.md), [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md), [API_CONTRACT.md](API_CONTRACT.md), and [BUSINESS_RULES.md](BUSINESS_RULES.md).

---

## Quick Start with Docker Compose

### 1. Create `.env`
```bash
cp .env.example .env
```
Update `MYSQL_PASSWORD` and `MYSQL_ROOT_PASSWORD` in `.env` (never commit `.env`).
*(Windows note: if port `3306` is already occupied on your host, set `MYSQL_PORT=3307` in `.env`. Containers communicate internally on `mysql:3306`.)*

### 2. Start All 4 Services (`mysql`, `mailpit`, `backend`, `frontend`)
```bash
docker compose up --build -d --wait
docker compose ps
```

### 3. Open Local Endpoints
| Service | URL |
| :--- | :--- |
| React Frontend | http://localhost:5173 |
| Spring Boot Health | http://localhost:8080/actuator/health |
| Swagger / OpenAPI UI | http://localhost:8080/swagger-ui.html |
| Mailpit Web UI (Captured Emails) | http://localhost:8025 |

### 4. Stop Containers
```bash
docker compose down
```

---

## Running Backend & Frontend Outside Docker (Optional)
1. Start MySQL 8 & Mailpit: `docker compose up -d mysql mailpit`
2. Run Backend (`local` profile):
   ```bash
   cd backend
   ./mvnw spring-boot:run   # Windows PowerShell: .\mvnw.cmd spring-boot:run
   ```
3. Run Frontend:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

---

## Demo Seed Data & Sample CSV (`local` Profile Only)

> **Security Warning:** Demo accounts are seeded **only** in the `local` profile via `LocalDemoDataSeeder` (`app.seed.enabled=true`). They are never created in `prod`.

Default local password for all 8 demo users: `LeadFlow@123` (override via `APP_DEMO_SEED_PASSWORD`).

| Role | Email |
| :--- | :--- |
| `ADMIN` | `admin@leadflow.local` |
| `MARKETING_MANAGER` | `marketing.manager@leadflow.local` |
| `CAMPAIGN_MANAGER` | `campaign.manager1@leadflow.local` |
| `CAMPAIGN_MANAGER` | `campaign.manager2@leadflow.local` |
| `SALES_AGENT` | `agent1@leadflow.local` |
| `SALES_AGENT` | `agent2@leadflow.local` |
| `SALES_AGENT` | `agent3@leadflow.local` |
| `UNDERWRITER` | `underwriter@leadflow.local` |

- **Products seeded:** `HEALTH`, `MOTOR`, `LIFE`
- **Sample CSV:** [sample-data/leadflow-demo-contacts.csv](sample-data/leadflow-demo-contacts.csv) (18 fictional records covering valid rows, duplicate email/phone, invalid email, missing name, invalid age, invalid phone, invalid state, invalid PIN, and empty fields).

---

## Verification & Test Commands
```bash
# Backend unit & context tests + JaCoCo report
cd backend && ./mvnw test

# Frontend lint, Vitest unit tests, and Vite production build
cd frontend && npm run lint && npm test && npm run build
```
