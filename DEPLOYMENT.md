# LeadFlow — Deployment Architecture (AWS `ap-southeast-2`)

## 1. Current Production / Demo Deployment (EC2 + Docker + RDS + S3 + Secrets Manager + SES)

```mermaid
flowchart TB
    subgraph AWS["AWS Region: ap-southeast-2 (Sydney)"]
        subgraph EC2["Amazon EC2 Instance"]
            FE["Docker: frontend (Nginx :80)"]
            BE["Docker: backend (Spring Boot :8080, prod profile)"]
            FE -->|"/api/* & /actuator/*"| BE
        end
        RDS[("Amazon RDS MySQL 8")]
        S3[("Amazon S3 Private Bucket\ncampaigns/*")]
        SM["AWS Secrets Manager\n(RDS & Runtime Secrets)"]
        SES["Amazon SES SMTP\nemail-smtp.ap-southeast-2.amazonaws.com:587"]

        BE -->|"Port 3306"| RDS
        BE -->|"IAM / S3 SDK v2"| S3
        BE -->|"STARTTLS :587"| SES
        SM -.->|"Injected via .env.demo"| BE
    end
```

### Key Components
- **EC2 + Docker Compose (`docker-compose.demo.yml`):**
  - `frontend`: `nginx:1.27-alpine` serving the Vite React production bundle and reverse-proxying `/api/*` and `/actuator/*` to `backend:8080`.
  - `backend`: `eclipse-temurin:21-jre-alpine` running Spring Boot (`SPRING_PROFILES_ACTIVE=prod`).
- **Amazon RDS (MySQL 8):** Managed relational database in `ap-southeast-2` with Flyway schema validation (`ddl-auto=validate`).
- **AWS Secrets Manager:** Stores RDS credentials and sensitive configuration values; injected into `.env.demo` on EC2 (never committed to Git).
- **Amazon S3 (`ap-southeast-2`):** Private bucket (`APP_STORAGE_PROVIDER=s3`, `APP_STORAGE_REGION=ap-southeast-2`) storing uploaded contact CSVs under `campaigns/<campaignId>/`.
- **Amazon SES (`ap-southeast-2`):** SMTP endpoint `email-smtp.ap-southeast-2.amazonaws.com:587` using `ap-southeast-2` SES SMTP credentials (`MAIL_USERNAME` = 20-char `AKIA...`, `MAIL_PASSWORD` = 44-char SES SMTP password) and a verified sender (`APP_EMAIL_FROM_ADDRESS`).

### Deploying Updates on EC2
```bash
cd /home/ec2-user/LEADFLOW-APPLICATION
git checkout develop && git pull origin develop
sudo DOCKER_CONFIG=/home/ec2-user/.docker docker compose --env-file .env.demo -f docker-compose.demo.yml up --build -d --force-recreate --wait
```

---

## 2. Local Development Environment (Docker Compose)
Run `docker compose up --build -d --wait` using `docker-compose.yml` to start:
- `mysql` (MySQL 8.0, port `3306`)
- `mailpit` (SMTP `1025`, Web UI `8025`)
- `backend` (Spring Boot `local` profile, port `8080`)
- `frontend` (React Vite dev server, port `5173`)

---

## 3. Security Rules
- Never commit `.env`, `.env.demo`, JWT signing keys, RDS passwords, or SES SMTP credentials.
- Keep the S3 bucket private with Block Public Access enabled.
- In SES Sandbox mode, both `APP_EMAIL_FROM_ADDRESS` and test recipient addresses must be verified in `ap-southeast-2`, and the sender domain must not fail DMARC alignment (`p=reject`).
