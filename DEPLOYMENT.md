# LeadFlow — Deployment Architecture

## 1. Local Development Environment (Docker Compose)
Single `docker-compose.yml` running:
- `mysql` (MySQL 8.0, port `3306`, persistent volume, healthcheck)
- `mailpit` (Web UI `8025`, SMTP `1025`)
- `backend` (Spring Boot `local` profile, port `8080`)
- `frontend` (React JS Vite dev server, port `5173`)

Secrets are never committed; `.env.example` documents required variables.

## 2. AWS Production Architecture
- **Frontend:** Vite React JS production build → Private Amazon S3 bucket (OAC) → **CloudFront** (HTTPS, SPA routing fallback).
- **Backend:** Internet → **Application Load Balancer** (HTTPS) → **ECS Fargate** running Spring Boot (`prod` profile).
- **Database:** **Amazon RDS MySQL 8** in private subnets (reachable only from ECS backend security group; automated backups enabled).
- **Storage:** Private **Amazon S3** bucket for imported CSV files and generated reports (`StorageService` → `S3StorageService`).
- **Email:** **Amazon SES** verified identity with SPF/DKIM (`EmailService` → `SesEmailService`).
- **Secrets & Monitoring:** **AWS Secrets Manager** injected via ECS task execution/task roles; **CloudWatch** log groups for backend/ECS logs.
- **CI/CD & Registry:** GitHub Actions → Build & test → Push backend image to **Amazon ECR** → Deploy ECS Fargate + sync frontend build to S3/CloudFront.

## 3. AWS Security Requirements
- Use IAM roles (ECS Task Role / OIDC) instead of long-lived IAM access keys.
- Never place RDS or S3 buckets on public access.
- Restrict CORS to the deployed CloudFront/custom HTTPS frontend origin.
- Never commit production `.env` files, JWT signing keys, DB passwords, or SMTP/SES credentials.

## 4. Cost Governance Notice
Before provisioning AWS resources in EPIC 10 (`LF-1006`+), estimate monthly costs (NAT Gateway vs VPC endpoints, Fargate vCPU/RAM, RDS single-AZ vs multi-AZ, ALB, CloudFront/S3/SES). Free-tier eligibility and exact billing depend on AWS account status, region, and current AWS pricing.
