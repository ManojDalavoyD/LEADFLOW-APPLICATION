# LeadFlow — Project Context

## 1. Overview
**LeadFlow** is a full-stack insurance campaign and lead management platform built as a clean, maintainable **modular monolith**.

Marketing teams use LeadFlow to create insurance product campaigns, upload and validate customer contact CSV files, send campaign emails, capture consented public customer responses, generate and assign leads to sales agents, calculate quotes, obtain underwriting approval, and convert leads into customers with role-scoped analytics.

## 2. End-to-End Business Workflow
1. Campaign Creation (Campaign Manager)
2. Campaign Approval / Rejection / Change Requests (Marketing Manager)
3. CSV Contact Import & Row-Level Validation Report (Campaign Manager)
4. Email Distribution (Mailpit locally / Amazon SES in production)
5. Customer Opens Campaign Link & Submits Consented Form (Public, no login)
6. Lead Creation & Transactional Round-Robin Assignment
7. Sales Agent Follow-Ups & Quote Generation (Health, Motor, Life)
8. Underwriting Review (for quotes crossing product thresholds)
9. Customer Acceptance & Lead-to-Customer Conversion
10. Role-Scoped Dashboards & Audit Trail

## 3. Technology Stack (Project Standard)
- **Backend:** Java 21, Spring Boot 3.x, Spring Web, Spring Security, Spring Data JPA (Hibernate), Bean Validation, Spring Mail, Spring Actuator, Maven Wrapper (`./mvnw`).
- **Frontend:** React + **JavaScript** (`.js` / `.jsx`, Vite), React Router, Axios, React Hook Form, Zod, responsive CSS.
- **Database:** **MySQL 8.x** with **Flyway** database migrations (`InnoDB`, `utf8mb4`).
- **Email:** Single `EmailService` abstraction → **Mailpit** SMTP locally, **Amazon SES** in AWS production.
- **File Storage:** Single `StorageService` abstraction → **Local filesystem** locally, **Private Amazon S3 bucket** in AWS production.
- **Containerization & Cloud:** Docker, Docker Compose, GitHub Actions, Amazon ECR, ECS Fargate, Application Load Balancer, RDS MySQL, S3, SES, Secrets Manager, CloudFront, CloudWatch.
- **Testing:** JUnit 5, Mockito, Spring Boot Integration Tests (MySQL Testcontainers), Vitest + React Testing Library, and separate Playwright E2E repository (`leadflow-e2e-tests`).

## 4. Application Roles
1. `ADMIN` — Platform administration, creates Marketing Manager & Underwriter accounts, activates/deactivates employees, views all data & audit logs.
2. `MARKETING_MANAGER` — Creates Campaign Manager & Sales Agent accounts, approves/rejects/requests changes on campaigns, views department performance.
3. `CAMPAIGN_MANAGER` — Creates/edits own draft campaigns, uploads CSV contacts, distributes approved campaign emails, views own campaign performance.
4. `SALES_AGENT` — Manages only assigned leads, records follow-ups, generates quotes, records customer acceptance & conversion.
5. `UNDERWRITER` — Reviews quotes requiring underwriting approval, approves/rejects with mandatory rejection reason, views review history.

## 5. Architectural Guardrails
- One Spring Boot backend, one React JS frontend, one MySQL database, one Docker Compose dev setup.
- No microservices, no Kafka, no Redis, no separate frontend apps per role.
- No fake buttons, hardcoded customer data, or silent duplicate overwrites.
- Backend security and ownership checks are mandatory on every API.
